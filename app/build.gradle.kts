import java.util.Properties

plugins {
    id("com.android.application")
}

val obxfDir = rootProject.file(providers.gradleProperty("obxf.dir").get()).canonicalFile

// storeFile, storePassword, keyAlias and keyPassword; without it, releases get the debug key
val signingFile = File(System.getProperty("user.home"), ".android/ddxf-release.properties")

android {
    namespace = "com.duddex.ddxf"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.duddex.ddxf"
        minSdk = 26 // first version with AAudio
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.1"

        ndk { abiFilters += "arm64-v8a" }

        externalNativeBuild {
            cmake {
                // the engine is far too slow unoptimised, so debug builds use Release too
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DCMAKE_BUILD_TYPE=Release",
                    "-DOBXF_DIR=${obxfDir.invariantSeparatorsPath}"
                )
            }
        }
    }

    buildFeatures { prefab = true }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    sourceSets["main"].assets.directories += "$obxfDir/assets/installer/Surge Synth Team/OB-Xf"

    // the desktop themes are 35 MB and unused here; the preset is the only one that names no licence
    androidResources { ignoreAssetsPattern = "!<dir>Themes:!Singing Noise.fxp" }

    signingConfigs {
        if (signingFile.exists()) {
            create("release") {
                val signing = Properties().apply { signingFile.inputStream().use { load(it) } }
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.google.oboe:oboe:1.11.2")
    testImplementation("junit:junit:4.13.2")
}
