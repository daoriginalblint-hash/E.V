plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    buildFeatures { buildConfig = true }
    namespace = "com.ev"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ev"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "0.3"
    }
    buildTypes {
        getByName("debug") { buildConfigField("boolean", "TESTS", "true") }
        getByName("release") { buildConfigField("boolean", "TESTS", "false") }
        // The test build at full speed: Android runs a debuggable app without optimizing it.
        create("demo") { initWith(getByName("debug")); isDebuggable = false; buildConfigField("boolean", "TESTS", "true"); matchingFallbacks += "debug" }
    }
    sourceSets { getByName("demo") { java.srcDir("src/debug/java"); manifest.srcFile("src/debug/AndroidManifest.xml") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
}
