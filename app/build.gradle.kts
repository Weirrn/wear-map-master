import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.legacy.kapt)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

val amapApiKey = providers.environmentVariable("AMAP_API_KEY").orNull
    ?: localProperties.getProperty("AMAP_API_KEY").orEmpty()

val emulatorUiMode = providers.gradleProperty("wearMapEmulatorUi")
    .map(String::toBoolean)
    .getOrElse(false)
val requestedAbi = providers.gradleProperty("wearMapAbi").orNull
val supportedAbis = if (emulatorUiMode) setOf("x86_64") else setOf("armeabi-v7a", "arm64-v8a")
require(requestedAbi == null || requestedAbi in supportedAbis) {
    "wearMapAbi must be one of: ${supportedAbis.joinToString()}"
}

fun String.asBuildConfigString(): String =
    "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""

android {
    namespace = "com.stillecho.wearmap"

    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.stillecho.wearmap"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-compat"

        manifestPlaceholders["AMAP_API_KEY"] = amapApiKey
        buildConfigField("String", "AMAP_API_KEY", amapApiKey.asBuildConfigString())
        buildConfigField("boolean", "EMULATOR_UI_MODE", emulatorUiMode.toString())

        ndk {
            if (requestedAbi != null) {
                abiFilters += requestedAbi
            } else if (emulatorUiMode) {
                abiFilters += "x86_64"
            }
        }

        testInstrumentationRunner = if (providers.gradleProperty("wearMapNativeGestureTest")
                .map(String::toBoolean).getOrElse(false)) {
            "com.stillecho.wearmap.ui.MapGestureDeviceTest"
        } else {
            "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            // 高德 SDK 仍会通过固定 R ID 读取内部资源，资源裁剪可能误删真机地图所需内容。
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        create("optimized") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    splits {
        abi {
            isEnable = !emulatorUiMode && requestedAbi == null
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = false
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.navigation)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.wear.core)
    implementation(libs.androidx.wear.ongoing)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.tiles.material)
    implementation(libs.guava)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    implementation(libs.kotlinx.coroutines.android)

    // 导航合包已经包含高德 3D 地图、定位和搜索能力，不重复引入单独地图 SDK。
    implementation(libs.amap.navigation)

    testImplementation(libs.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
