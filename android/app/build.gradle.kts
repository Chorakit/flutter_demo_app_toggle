plugins {
    id("com.android.application")
    id("kotlin-android")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.unks.demoApp"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }

    defaultConfig {
        ndk {
            abiFilters.addAll(setOf("x86", "armeabi-v7a", "arm64-v8a", "x86_64"))
        }
        // TODO: Specify your own unique Application ID (https://developer.android.com/studio/build/application-id.html).
        applicationId = "com.unks.demoApp"
        // You can update the following values to match your application needs.
        // For more information, see: https://flutter.dev/to/review-gradle-config.
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    buildTypes {
        release {
            // TODO: Add your own signing config for the release build.
            // Signing with the debug keys for now, so `flutter run --release` works.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        viewBinding = true
    }
}

flutter {
    source = "../.."
}


dependencies {
    implementation("com.google.code.gson:gson:2.8.2")
    implementation("com.google.android.gms:play-services-base:18.0.1")
    implementation("com.getkeepsafe.relinker:relinker:1.4.4")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("com.google.android.material:material:1.9.0")
    implementation(files("libs/cryptota-android-4.9.1.0.aar"))
    implementation(files("libs/securefileio-android-4.9.1.0.aar"))
    implementation(files("libs/vos-app-protection-android-4.10.3.0.aar"))
    implementation(files("libs/vos-processor-android-4.10.5.3.aar"))
    implementation(files("libs/cuckoofilter4j-1.0.3-customized-jar-without-dependencies.jar"))

    implementation("com.google.code.gson:gson:2.8.2")
    implementation("com.google.android.gms:play-services-base:18.0.1")
    implementation("com.getkeepsafe.relinker:relinker:1.4.4")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("com.google.android.material:material:1.9.0")
    implementation(files("libs/vos-app-protection-android-4.10.3.0.aar"))
    implementation(files("libs/vos-processor-android-4.10.5.3.aar"))
    implementation(files("libs/cuckoofilter4j-1.0.3-customized-jar-without-dependencies.jar"))
}
