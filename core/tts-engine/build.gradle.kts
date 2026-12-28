plugins {
    alias(libs.plugins.iridium.android.library)
    alias(libs.plugins.iridium.hilt)
}

android {
    namespace = "com.iridium.core.ttsengine"

    defaultConfig {
        // The vendored synthesis AAR ships native code for these ABIs only.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    packaging {
        resources {
            // Archive/transport jars ship duplicate metadata files.
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/NOTICE.txt"
        }
    }
}

dependencies {
    implementation(project(":core:tts"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.commons.compress)
    implementation(libs.javax.inject)
    // Flat-file vendored inference runtime. See NOTICE.md for provenance.
    implementation(files("libs/sherpa-onnx-static-link-onnxruntime-1.13.8.aar"))

    testImplementation(libs.bundles.test.common)
}
