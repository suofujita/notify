plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "vn.nhacnho"
    compileSdk = 35

    defaultConfig {
        applicationId = "vn.nhacnho"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // App dùng cá nhân: ký bằng key debug để cài thẳng lên máy
            signingConfig = signingConfigs.getByName("debug")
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
    }
    lint {
        abortOnError = false
    }
    packaging {
        // Thư viện Anthropic (Jackson, OkHttp…) có các file META-INF trùng tên
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*",
                "META-INF/INDEX.LIST", "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            )
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    // Chat với AI: SDK chính thức của Anthropic (Claude)
    implementation("com.anthropic:anthropic-java:3.21.0")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Đọc / vẽ mã QR (mục "Mã QR")
    implementation("com.google.zxing:core:3.5.3")
    // Scan tài liệu giấy thành PDF (trình scan của Google, chạy qua Play Services)
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
}
