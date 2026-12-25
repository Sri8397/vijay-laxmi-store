import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The signing key stays outside the repository: name it in local.properties.
val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun setting(name: String): String? = (project.findProperty(name) as String?) ?: local.getProperty(name)

android {
    namespace = "com.vijaylaxmi.shop"
    compileSdk = 37

    defaultConfig {
        applicationId = "in.vijaylaxmi.shop"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    val keystore = setting("SHOP_KEYSTORE_PATH")
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = setting("SHOP_KEYSTORE_PASSWORD")
            keyAlias = setting("SHOP_KEY_ALIAS")
            keyPassword = setting("SHOP_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // The emulator's name for the computer it runs on.
            buildConfigField("String", "SHOP_URL", "\"${setting("shopUrl") ?: "http://10.0.2.2:3600"}\"")
        }
        release {
            buildConfigField("String", "SHOP_URL", "\"${setting("shopUrl") ?: "https://vijay-laxmi-store.onrender.com"}\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.00"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
