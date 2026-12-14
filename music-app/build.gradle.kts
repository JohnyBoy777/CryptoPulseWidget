plugins { id("com.android.application") }

android {
    namespace = "com.steppebeat.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.steppebeat.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    // Нужен только FileProvider: через него системная камера сохраняет фото обложки.
    implementation("androidx.core:core:1.13.1")
}
