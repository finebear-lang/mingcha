import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

android {
    namespace = "com.mingcha.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mingcha.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "1.7.0"
        resourceConfigurations += listOf("zh", "en")
    }

    // 发布签名：路径与口令从本机 ~/.gradle/gradle.properties 读取，不写进仓库，也不设默认口令。
    // 本机没有配置密钥时退回 debug 签名，保证 CI 和临时构建仍能出包；
    // 但 CI 会把 debug 签名的产物改名成 -DEBUG-SIGNED，避免被误当正式包。
    val ksPath: String = (project.findProperty("MINGCHA_STORE_FILE") as String?) ?: ""
    val ksFile: File? = if (ksPath.isEmpty()) null else file(ksPath)
    val hasKey = ksFile != null && ksFile.exists()

    signingConfigs {
        if (hasKey && ksFile != null) {
            create("release") {
                storeFile = ksFile
                storePassword = project.findProperty("MINGCHA_STORE_PASSWORD") as String?
                keyAlias = (project.findProperty("MINGCHA_KEY_ALIAS") as String?) ?: "mingcha"
                keyPassword = project.findProperty("MINGCHA_KEY_PASSWORD") as String?
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version")
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
