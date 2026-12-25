plugins {
    id("com.android.application")
}

val obxfDir = rootProject.file(providers.gradleProperty("obxf.dir").get()).canonicalFile

android {
    namespace = "com.duddex.obxf"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.duddex.obxf"
        minSdk = 26 // first version with AAudio
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"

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

    // the desktop themes are 35 MB and unused here
    androidResources { ignoreAssetsPattern = "!<dir>Themes" }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
