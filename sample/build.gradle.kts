import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Test values from sdk/android/local.properties (never committed): rewardrail.sample.endpoint, .placementKey, .secret
val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun localValue(key: String, default: String = "") = "\"" + local.getProperty(key, default) + "\""

android {
    namespace = "com.rewardrail.sample"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rewardrail.sample"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "RR_ENDPOINT", localValue("rewardrail.sample.endpoint", "http://10.0.2.2:8200"))
        buildConfigField("String", "RR_PLACEMENT_KEY", localValue("rewardrail.sample.placementKey"))
        buildConfigField("String", "RR_SECRET", localValue("rewardrail.sample.secret"))
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
}

dependencies {
    implementation(project(":offerwall"))
}
