package com.maisagip.app.data

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import java.io.File
import java.util.UUID

class StagedMediaStore(context: Context) {
    private val appContext = context.applicationContext
    private val stagingRoot = File(appContext.filesDir, "staging")
    private val preferences = appContext.getSharedPreferences("staged_media", Context.MODE_PRIVATE)

    @Synchronized
    fun currentFiles(): List<File> {
        val id = preferences.getString(KEY_ID, null) ?: return emptyList()
        return File(stagingRoot, id).listFiles()
            ?.filter(File::isFile)
            ?.sortedBy(File::getName)
            .orEmpty()
    }

    @Synchronized
    fun replaceFromUris(uris: List<Uri>): List<File> {
        require(uris.size in 1..12) { "Choose at least one photo." }
        val previousId = preferences.getString(KEY_ID, null)
        val id = UUID.randomUUID().toString()
        val directory = File(stagingRoot, id)
        check(directory.mkdirs()) { "Could not prepare private photo storage." }
        try {
            uris.forEachIndexed { index, uri ->
                val extension = when (appContext.contentResolver.getType(uri)?.lowercase()) {
                    "image/png" -> "png"
                    "image/heic" -> "heic"
                    "image/heif" -> "heif"
                    else -> "jpg"
                }
                val destination = File(directory, "%03d.%s".format(java.util.Locale.ROOT, index + 1, extension))
                val input = appContext.contentResolver.openInputStream(uri)
                    ?: error("Could not read the selected photo.")
                input.use { source -> destination.outputStream().use { output -> source.copyTo(output) } }
            }
            preferences.edit(commit = true) { putString(KEY_ID, id) }
            previousId?.let { File(stagingRoot, it).deleteRecursively() }
            return currentFiles()
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    @Synchronized
    fun createCameraOutput(): File {
        require(currentFiles().size < 12) { "Remove a photo before adding more than 12 views." }
        val directory = currentDirectory(createIfMissing = true)
        return File(directory, "${UUID.randomUUID()}.jpg")
    }

    @Synchronized
    fun addCameraOutput(file: File) {
        val directory = currentDirectory(createIfMissing = true)
        if (file.parentFile != directory) {
            val target = File(directory, "${UUID.randomUUID()}.jpg")
            file.copyTo(target, overwrite = false)
            file.delete()
        }
        preferences.edit { putString(KEY_ID, directory.name) }
    }

    @Synchronized
    fun remove(file: File) {
        file.delete()
        if (currentFiles().isEmpty()) clear()
    }

    @Synchronized
    fun clear() {
        val id = preferences.getString(KEY_ID, null)
        if (id != null) File(stagingRoot, id).deleteRecursively()
        preferences.edit { clear() }
    }

    private fun currentDirectory(createIfMissing: Boolean): File {
        val existingId = preferences.getString(KEY_ID, null)
        val id = existingId ?: UUID.randomUUID().toString()
        val directory = File(stagingRoot, id)
        if (createIfMissing) check(directory.mkdirs() || directory.isDirectory) {
            "Could not prepare private photo storage."
        }
        if (existingId == null && createIfMissing) {
            preferences.edit(commit = true) { putString(KEY_ID, id) }
        }
        return directory
    }

    companion object {
        private const val KEY_ID = "current_id"
    }
}
