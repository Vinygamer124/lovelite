plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Biến môi trường rỗng (ví dụ GitHub Secrets chưa đặt) coi như không có.
fun env(name: String, default: String): String = System.getenv(name)?.takeIf { it.isNotBlank() } ?: default

android {
    namespace = "dev.lovelite"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.lovelite"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2.0"
        resourceConfigurations += listOf("vi", "en")
    }

    // Chữ ký CỐ ĐỊNH: mọi bản build (máy bạn hay GitHub Actions) đều ký bằng cùng một khoá
    // app/lovelite.jks nên APK mới luôn cài đè được lên bản cũ mà không mất dữ liệu.
    // Muốn dùng khoá riêng/bí mật: đặt biến môi trường LOVELITE_KEYSTORE, LOVELITE_STORE_PASSWORD,
    // LOVELITE_KEY_ALIAS, LOVELITE_KEY_PASSWORD (ví dụ từ GitHub Secrets). ĐỪNG làm mất file khoá.
    signingConfigs {
        create("fixed") {
            storeFile = file(env("LOVELITE_KEYSTORE", "lovelite.jks"))
            storePassword = env("LOVELITE_STORE_PASSWORD", "lovelite-love-2026")
            keyAlias = env("LOVELITE_KEY_ALIAS", "lovelite")
            keyPassword = env("LOVELITE_KEY_PASSWORD", "lovelite-love-2026")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("fixed")
        }
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
}

dependencies {
    // Material 3 (kéo theo AppCompat). R8 cắt gọn nên APK chỉ tăng vài MB.
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
