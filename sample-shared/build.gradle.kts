// Sample code shared by the Android sample (:sample) and the iOS sample app (iosApp/, #185):
// the year <-> month Zoom screen and the year overview pieces it reuses. Never published.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    // Already on the classpath through build-logic (orrery.cmp-library), so no version here.
    id("com.android.kotlin.multiplatform.library")
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
    id("orrery.lint")
}

kotlin {
    jvmToolchain(17)

    android {
        namespace = "me.kozakov.orrery.sample.shared"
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
        minSdk = 24
    }

    // The iOS sample app links this framework through embedAndSignAppleFrameworkForXcode.
    // No iosX64: Compose Multiplatform no longer publishes Intel simulator klibs.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "SampleShared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":orrery-compose"))
            implementation(project(":orrery-lunar"))
            implementation(libs.cmp.foundation)
            implementation(libs.cmp.material3)
            implementation(libs.cmp.material.icons.core)
        }
        androidMain.dependencies {
            // The Android sample keeps the androidx versions it used before this module existed.
            implementation(project.dependencies.platform(libs.compose.bom))
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.core)
        }
    }
}

// The lint plugin's plain `detekt` task only scans src/main and src/test by default.
detekt {
    source.setFrom(
        fileTree("src") {
            include("*/kotlin/**/*.kt")
        },
    )
}
