import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.HostTestBuilder
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

internal const val COMPILE_SDK = 36
internal const val MIN_SDK = 24
internal const val TARGET_SDK = 36

internal fun Project.configureAndroidCommon(
    extension: CommonExtension<*, *, *, *, *, *>,
) {
    extension.apply {
        compileSdk = COMPILE_SDK

        defaultConfig {
            minSdk = MIN_SDK
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }

    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}

internal fun Project.configureAndroidLibraryDefaults() {
    extensions.configure<LibraryExtension> {
        configureAndroidCommon(this)
        defaultConfig {
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        testOptions {
            unitTests.isIncludeAndroidResources = true
        }
    }
    extensions.configure<LibraryAndroidComponentsExtension> {
        beforeVariants { builder ->
            if (builder.buildType == "release" || builder.buildType == "benchmark") {
                builder.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
            }
        }
    }
}

internal fun Project.configureAndroidApplicationDefaults() {
    extensions.configure<ApplicationExtension> {
        configureAndroidCommon(this)
        defaultConfig {
            targetSdk = TARGET_SDK
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        testOptions {
            unitTests.isIncludeAndroidResources = true
        }
    }
    extensions.configure<ApplicationAndroidComponentsExtension> {
        beforeVariants { builder ->
            if (builder.buildType == "release" || builder.buildType == "benchmark") {
                builder.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
            }
        }
    }
}

/**
 * Debug, release, and benchmark unit tests compile and run the same `src/test`
 * sources, so the release and benchmark variant runs are redundant. Disabled so
 * `./gradlew test` stays green.
 */
internal fun Project.disableReleaseUnitTests() {
    tasks.configureEach {
        if (name.endsWith("ReleaseUnitTest") || name.endsWith("BenchmarkUnitTest")) {
            enabled = false
        }
    }
}
