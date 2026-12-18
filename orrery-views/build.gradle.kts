import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

// Android View (XML) wrapper around the Orrery Compose calendar (#141). Android only, so the
// module skips orrery.cmp-library (desktop/iOS/wasmJs targets) and configures the same
// Android-KMP target inline: host tests in src/androidHostTest, ABI validation, KDoc gate.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("orrery.lint")
    id("orrery.publish")
    alias(libs.plugins.roborazzi)
}

kotlin {
    explicitApi()
    jvmToolchain(17)

    android {
        namespace = "me.kozakov.orrery.views"
        compileSdk {
            version =
                release(
                    libs.versions.compile.sdk
                        .asProvider()
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.compile.sdk.minor
                            .get()
                            .toInt()
                }
        }
        // Same floor as orrery-compose (Compose 1.13 declares minSdk 24).
        minSdk = 24
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
    }

    // Opt-in API carries no compatibility promise, so it stays out of the dump (#89): the
    // experimental date and month input views (#198) are excluded by their marker, as in
    // orrery.cmp-library.
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation {
        filters {
            exclude {
                annotatedWith.addAll(
                    "me.kozakov.orrery.ExperimentalOrreryApi",
                    "me.kozakov.orrery.InternalOrreryApi",
                )
            }
        }
    }

    sourceSets {
        androidMain.dependencies {
            api(project(":orrery-core"))
            // OrreryCalendarView extends AbstractComposeView, so androidx.compose.ui is on a
            // consumer's compile classpath. orrery-compose types never appear in this ABI.
            api(project.dependencies.platform(libs.compose.bom))
            api(libs.compose.ui)
            implementation(project(":orrery-compose"))
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit4)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.ext.junit)
            implementation(project.dependencies.platform(libs.compose.bom))
            implementation(libs.compose.ui.test.junit4)
            implementation(libs.compose.ui.test.manifest)
            implementation(libs.activity.compose)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
            implementation(project(":orrery-views:test-theme"))
        }
    }
}

roborazzi {
    outputDir.set(file("src/androidHostTest/snapshots"))
}

// Same as orrery-widget: CI's testAndroidHostTest run also verifies the goldens, so a missing
// or changed golden fails it. Record and compare runs keep their own mode.
val roborazziModeRequested =
    gradle.startParameter.taskNames.any { name ->
        listOf("recordRoborazzi", "compareRoborazzi", "verifyAndRecordRoborazzi").any { it in name }
    }
if (!roborazziModeRequested) {
    tasks.named { it == "testAndroidHostTest" }.configureEach {
        finalizedBy("verifyRoborazziAndroidHostTest")
    }
}

// The lint plugin's plain `detekt` task only scans src/main and src/test by default.
detekt {
    config.from(rootProject.file("config/detekt/detekt-library.yml"))
    source.setFrom(
        fileTree("src") {
            include("*/kotlin/**/*.kt")
        },
    )
}

// The Android-KMP plugin has a single variant, so the host-test task has no "Debug" suffix.
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Alias for testAndroidHostTest."
    dependsOn("testAndroidHostTest")
}
