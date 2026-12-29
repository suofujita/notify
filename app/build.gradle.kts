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
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Đọc / vẽ mã QR (mục "Mã QR")
    implementation("com.google.zxing:core:3.5.3")
    // Đọc PDF: PDFium bản mới kèm app (đọc được nhiều file hơn PdfRenderer có sẵn, hỗ trợ PDF có mật khẩu)
    implementation("io.legere:pdfiumandroid:1.0.30")
    // Scan tài liệu giấy thành PDF (trình scan của Google, chạy qua Play Services)
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    // Quét mã QR bằng camera (trình quét của Google, không cần quyền camera)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
