plugins { id("com.android.application") }

android {
    namespace = "com.cryptopulse.widget"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cryptopulse.widget"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
