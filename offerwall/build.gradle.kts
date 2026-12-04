import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("maven-publish")
}

val sdkVersion = providers.gradleProperty("rewardrail.sdkVersion").get()

android {
    namespace = "com.rewardrail.offerwall"
    compileSdk = 35

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("String", "SDK_VERSION", "\"$sdkVersion\"")
        buildConfigField("String", "DEFAULT_ENDPOINT", "\"${providers.gradleProperty("rewardrail.endpoint").get()}\"")
        buildConfigField("long", "INTEGRITY_CLOUD_PROJECT", providers.gradleProperty("rewardrail.integrityCloudProject").getOrElse("0") + "L")
    }

    buildFeatures { buildConfig = true }

    buildTypes {
        release { isMinifyEnabled = false }   // the app's own R8 shrinks it, with consumer-rules.pro
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    testOptions { unitTests.isReturnDefaultValues = true }

    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

kotlin {
    explicitApi()   // nothing public by accident
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
        freeCompilerArgs.add("-Xjvm-default=all")   // listener methods with bodies stay optional for Java apps too
    }
}

dependencies {
    compileOnly("androidx.annotation:annotation:1.1.0")
    implementation("com.google.android.play:integrity:1.6.0")
    implementation("com.google.android.gms:play-services-tasks:18.4.1")
    // Optional: used only when the app itself adds play-services-ads-identifier AND the user allowed it.
    // The SDK never adds the AD_ID permission on its own.
    compileOnly("com.google.android.gms:play-services-ads-identifier:18.3.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "com.rewardrail"
            artifactId = "offerwall"
            version = sdkVersion
            afterEvaluate { from(components["release"]) }
            pom {
                name.set("Rewardrail Offerwall")
                description.set("Rewardrail offerwall for Android apps: open the offerwall, get events, no device identifiers collected.")
            }
        }
    }
    repositories {
        maven { name = "local"; url = uri(layout.buildDirectory.dir("repo")) }
    }
}
