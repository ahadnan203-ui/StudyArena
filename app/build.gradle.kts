plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.adnan.studyarena"; compileSdk = 35
    defaultConfig { applicationId = "com.adnan.studyarena.hsc2026"; minSdk = 24; targetSdk = 34; versionCode = 3; versionName = "2.1" }
    signingConfigs { create("release") { storeFile = file("release.jks"); storePassword = "123456"; keyAlias = "studyarena"; keyPassword = "123456" } }
    buildTypes { release { signingConfig = signingConfigs.getByName("release"); isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false; abortOnError = false }
}
dependencies {}
