import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.maisagip.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.maisagip.app"
        minSdk = 28
        targetSdk = 35
        versionCode = 4
        versionName = "1.0.3-compat"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        noCompress += "onnx"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")

    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")

    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")

    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
}

val verifyBundledModels = tasks.register("verifyBundledModels") {
    val modelDirectory = layout.projectDirectory.dir("src/main/assets/models")
    val requiredFiles = listOf(
        "model_manifest.json",
        "corn_ear_segmenter.onnx",
        "corn_variety_classifier.onnx",
        "corn_defect_detector.onnx",
    )
    inputs.files(requiredFiles.map { modelDirectory.file(it) })
    doLast {
        val missing = requiredFiles.filterNot { modelDirectory.file(it).asFile.isFile }
        check(missing.isEmpty()) {
            "Missing bundled ONNX assets: ${missing.joinToString()}. Run python -m training.export_android_models before building the app."
        }
        val manifest = groovy.json.JsonSlurper().parse(modelDirectory.file("model_manifest.json").asFile) as Map<*, *>
        val models = manifest["models"] as Map<*, *>
        models.values.forEach { value ->
            val spec = value as Map<*, *>
            val file = modelDirectory.file(spec["file"] as String).asFile
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val checksum = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            check(checksum == spec["sha256"]) { "Bundled model checksum mismatch: ${file.name}" }
        }
    }
}

tasks.configureEach {
    if (name.matches(Regex("package(Debug|Release)(Bundle)?"))) dependsOn(verifyBundledModels)
}
