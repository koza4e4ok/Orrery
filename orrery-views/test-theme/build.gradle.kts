// Test-only resources for the orrery-views host tests (#141): an app-defined set of the
// Material Components colour attributes and themes that set them, as an app with Material
// Components has, so the views' by-name attribute lookup runs for real. Unit tests cannot have
// Android resources of their own, hence this module. Never published.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "me.kozakov.orrery.views.testtheme"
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
        minSdk = 24
    }
}
