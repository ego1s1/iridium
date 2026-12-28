plugins {
    alias(libs.plugins.iridium.android.library)
    alias(libs.plugins.iridium.android.store)
    alias(libs.plugins.iridium.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.iridium.core.data"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:tts"))
    implementation(project(":epub-core"))
    implementation(project(":epub-engine"))
    implementation(project(":epub-native"))
    implementation(libs.readium.shared)
    implementation(libs.readium.streamer)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    // Drive sync transport: Play-channel builds only.
    "playImplementation"(libs.play.services.auth)
    "playImplementation"(libs.google.api.client.android)
    "playImplementation"(libs.google.http.client.gson)
    "playImplementation"(libs.google.api.services.drive)

    testImplementation(libs.bundles.test.common)
    testImplementation(libs.turbine)
    testImplementation(libs.androidx.room.runtime)
    testImplementation(libs.androidx.room.ktx)
    testImplementation(project(":core:testing"))
    testImplementation(project(":core:test-fakes"))
}
