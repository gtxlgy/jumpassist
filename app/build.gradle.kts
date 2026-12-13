plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.gtxlgy.jumpassist"
    compileSdk = 37
    // kyant 的 backdrop 2.0.2 按 37.2 编译，AGP 9 用 minor 版本表达
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.gtxlgy.jumpassist"
        minSdk = 30
        targetSdk = 34
        versionCode = 12
        versionName = "2.7.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    signingConfigs {
        create("release") {
            // 仓库内固定密钥：保证每次构建签名一致，可以直接覆盖安装。
            // 这是个人项目的自签名证书，密码公开；上架商店请换成自己的私钥。
            storeFile = file("jumpassist.jks")
            storePassword = "jumpassist"
            keyAlias = "jumpassist"
            keyPassword = "jumpassist"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    buildFeatures {
        compose = true
    }

    sourceSets["main"].kotlin.srcDirs("src/main/kotlin")
    sourceSets["main"].jniLibs.srcDirs("src/main/jniLibs")
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    // MIUI/HyperOS 设计语言：miuix 原库
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
}
