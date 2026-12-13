plugins {
    id("com.android.application")
    // Flutter 的 Gradle 插件必须在 Android 插件之后应用。
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    namespace = "com.gtxlgy.jumpassist"
    compileSdk = flutter.compileSdkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.gtxlgy.jumpassist"
        // 无障碍截图 API 从 Android 11（API 30）开始提供。
        minSdk = 30
        targetSdk = 34
        versionCode = 6
        versionName = "2.1.0"
    }

    buildTypes {
        release {
            // 本地调试签名：先能装、能跑，再谈上架。
            signingConfig = signingConfigs.getByName("debug")
            // AGP 9 的 release 默认会开资源收缩，而它要求同时开会代码收缩；
            // 这里两个都显式关掉，包大一点但不会误删反射用到的资源。
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}
