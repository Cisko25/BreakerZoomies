import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localProp(key: String, default: String = ""): String =
    localProps.getProperty(key, default).replace("\"", "\\\"")

val natives: Configuration by configurations.creating

android {
    namespace = "com.breakerzoomies.game"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.breakerzoomies.game"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        // Note: GOOGLE_CLIENT_SECRET is NEVER placed in the APK (lives in server/.env only)
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${localProp("GOOGLE_CLIENT_ID")}\"")
        buildConfigField("String", "GOOGLE_REDIRECT_URI", "\"${localProp("GOOGLE_REDIRECT_URI")}\"")
        buildConfigField("String", "API_BASE_URL", "\"${localProp("API_BASE_URL")}\"")
        buildConfigField("String", "WS_URL", "\"${localProp("WS_URL")}\"")
        buildConfigField("String", "FIREBASE_DB_URL", "\"${localProp("FIREBASE_DB_URL")}\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("libs")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":client"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation(libs.gdx.backend.android)
    val gdxVersion = libs.versions.gdx.get()
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-arm64-v8a")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-armeabi-v7a")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-x86_64")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-x86")

    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.register("copyAndroidNatives") {
    inputs.files(natives)
    outputs.dir(file("libs"))
    doLast {
        natives.files.forEach { jar ->
            val outputDir = when {
                jar.name.endsWith("natives-arm64-v8a.jar") -> file("libs/arm64-v8a")
                jar.name.endsWith("natives-armeabi-v7a.jar") -> file("libs/armeabi-v7a")
                jar.name.endsWith("natives-x86_64.jar") -> file("libs/x86_64")
                jar.name.endsWith("natives-x86.jar") -> file("libs/x86")
                else -> null
            }
            outputDir?.let { dir ->
                dir.mkdirs()
                copy {
                    from(zipTree(jar))
                    into(dir)
                    include("*.so")
                }
            }
        }
    }
}

tasks.matching { it.name.contains("preBuild") }.configureEach {
    dependsOn("copyAndroidNatives")
}
