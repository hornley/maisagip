package com.maisagip.app.inference

import android.content.Context
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.TensorInfo
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import java.security.MessageDigest
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.StandardCopyOption

enum class ModelTask(val manifestKey: String) {
    SEGMENTER("segmenter"),
    CLASSIFIER("classifier"),
    DETECTOR("detector"),
}

data class TensorOutput(val shape: LongArray, val values: FloatArray)

private data class ModelSpec(
    val file: String,
    val sha256: String,
    val inputName: String,
    val outputNames: List<String>,
    val classNames: List<String>,
)

class OnnxModels private constructor(
    private val environment: OrtEnvironment,
    private val specs: Map<ModelTask, ModelSpec>,
    private val context: Context,
    private val root: File,
    private val intraOpThreads: Int,
    private val verifiedFiles: MutableSet<String>,
) : AutoCloseable {
    private val sessions = mutableMapOf<ModelTask, OrtSession>()

    fun newWorker(threads: Int): OnnxModels = OnnxModels(environment, specs, context, root, threads, verifiedFiles)

    fun classNames(task: ModelTask): List<String> = specs.getValue(task).classNames

    @Synchronized
    fun run(task: ModelTask, input: FloatArray, shape: LongArray): Map<String, TensorOutput> {
        val spec = specs.getValue(task)
        val session = sessions.getOrPut(task) { openSession(task, spec) }
        val tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(input), shape)
        tensor.use {
            session.run(mapOf(spec.inputName to tensor)).use { result ->
                return spec.outputNames.associateWith { name ->
                    val output = result.get(name).orElseThrow {
                        IllegalStateException("${task.name.lowercase()} model output '$name' is missing.")
                    } as? OnnxTensor ?: error("${task.name.lowercase()} output '$name' is not a tensor.")
                    val info = output.info
                    val values = FloatArray(output.floatBuffer.remaining())
                    output.floatBuffer.duplicate().get(values)
                    TensorOutput(info.shape, values)
                }
            }
        }
    }

    @Synchronized
    fun isWarm(): Boolean = ModelTask.entries.all { it in sessions }

    @Synchronized
    fun warm(task: ModelTask) {
        sessions.getOrPut(task) { openSession(task, specs.getValue(task)) }
    }

    @Synchronized
    fun release(task: ModelTask) {
        sessions.remove(task)?.close()
    }

    @Synchronized
    override fun close() {
        sessions.values.forEach { it.close() }
        sessions.clear()
    }

    private fun openSession(task: ModelTask, spec: ModelSpec): OrtSession {
        val modelFile = File(root, spec.file)
        if (!modelFile.isFile || spec.file !in verifiedFiles) {
            if (!modelFile.isFile || sha256(modelFile) != spec.sha256) {
                val temporary = File.createTempFile("model-", ".partial", root)
                try {
                    context.assets.open("models/${spec.file}").use { input ->
                        temporary.outputStream().use { output -> input.copyTo(output) }
                    }
                    check(sha256(temporary) == spec.sha256) { "The bundled ${task.manifestKey} model failed its checksum." }
                    Files.move(temporary.toPath(), modelFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                } finally {
                    temporary.delete()
                }
            }
            verifiedFiles += spec.file
        }
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(intraOpThreads)
        }
        val session = try {
            environment.createSession(modelFile.absolutePath, options)
        } finally {
            options.close()
        }
        try {
            check(spec.inputName in session.inputNames) { "The bundled ${task.manifestKey} model has an unexpected input." }
            check(session.outputNames.containsAll(spec.outputNames)) { "The bundled ${task.manifestKey} model has unexpected outputs." }
            val input = session.inputInfo.getValue(spec.inputName).info as? TensorInfo
                ?: error("The bundled ${task.manifestKey} model input is not a tensor.")
            val size = if (task == ModelTask.CLASSIFIER) 448L else 640L
            check(input.type == OnnxJavaType.FLOAT && input.shape.contentEquals(longArrayOf(1, 3, size, size))) {
                "The bundled ${task.manifestKey} model has an unsupported input shape or type."
            }
            return session
        } catch (error: Exception) {
            session.close()
            throw error
        }
    }

    companion object {
        fun load(context: Context): OnnxModels {
            val appContext = context.applicationContext
            val manifest = try {
                appContext.assets.open("models/model_manifest.json").bufferedReader().use {
                    JSONObject(it.readText())
                }
            } catch (error: Exception) {
                throw IllegalStateException("The bundled model manifest could not be read.", error)
            }
            require(manifest.getInt("schema_version") == 1) { "Unsupported offline model manifest version." }
            val root = File(appContext.noBackupFilesDir, "models")
            check(root.mkdirs() || root.isDirectory) { "Private model storage could not be created." }
            val legacyRoot = File(appContext.filesDir, "models")
            legacyRoot.listFiles()?.filter { it.extension == "onnx" }?.forEach { legacy ->
                val destination = File(root, legacy.name)
                if (!destination.exists()) Files.move(legacy.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
            }
            val environment = OrtEnvironment.getEnvironment()
            val specs = ModelTask.entries.associateWith { task ->
                val entry = manifest.getJSONObject("models").getJSONObject(task.manifestKey)
                ModelSpec(
                    file = entry.getString("file"),
                    sha256 = entry.getString("sha256"),
                    inputName = entry.getString("input_name"),
                    outputNames = entry.getJSONArray("output_names").let { names ->
                        (0 until names.length()).map(names::getString)
                    },
                    classNames = entry.getJSONArray("class_names").let { names ->
                        (0 until names.length()).map(names::getString)
                    },
                )
            }
            require(specs.values.all { File(it.file).name == it.file && it.sha256.matches(Regex("[a-fA-F0-9]{64}")) }) {
                "The bundled model metadata is invalid."
            }
            return OnnxModels(
                environment,
                specs,
                appContext,
                root,
                Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
                java.util.Collections.synchronizedSet(mutableSetOf()),
            )
        }

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }
    }
}
