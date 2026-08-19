plugins {
    id("informedcitizen.android.library")
}

android {
    namespace = "com.informedcitizen.core.testing"
}

dependencies {
    api(project(":core:crash"))
    api(project(":core:datastore"))
    api(project(":core:database"))

    // WindowInsetsCompat, for the window-inset dispatch helper that Compose
    // render tests use to simulate a display cutout / keyboard.
    api(libs.androidx.core.ktx)
}
