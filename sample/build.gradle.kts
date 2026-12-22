plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.baselineprofile)
    id("orrery.lint")
}

android {
    namespace = "me.kozakov.orrery.sample"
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

    defaultConfig {
        applicationId = "me.kozakov.orrery.sample"
        minSdk = 24
        targetSdk =
            libs.versions.compile.sdk
                .asProvider()
                .get()
                .toInt()
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("roborazzi.test.record", "true")
            it.maxHeapSize = "4g"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // The Zoom screen and the year overview pieces, shared with the iOS sample app (#185).
    implementation(project(":sample-shared"))
    implementation(project(":orrery-compose"))
    implementation(project(":orrery-lunar"))
    implementation(project(":orrery-calendars"))
    implementation(project(":orrery-holidays"))
    implementation(project(":orrery-widget"))
    implementation(project(":orrery-views"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.activity.compose)
    implementation(libs.androidx.profileinstaller)
    // The home-screen widget glue. Glance stays in :sample, which is never published.
    implementation(libs.glance.appwidget)
    // The Views (XML) screen's Material3 XML theme. Sample-only: orrery-views reads the theme
    // colours by attribute name and does not depend on Material Components.
    implementation(libs.material.components)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
