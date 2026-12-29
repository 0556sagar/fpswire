plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.sagar.fpswire"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sagar.fpswire"
        minSdk = 26
        targetSdk = 35
        // CI passes a monotonically increasing semantic version code for every release.
        versionCode = providers.gradleProperty("VERSION_CODE").orNull?.toIntOrNull()
            ?.takeIf { it > 0 } ?: 1
        val requestedVersionName = providers.gradleProperty("VERSION_NAME").orNull?.removePrefix("v")
        versionName = requestedVersionName
            ?.takeIf { it.matches(Regex("\\d+\\.\\d+\\.\\d+")) } ?: "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // libsu (KernelSU Next / Magisk / APatch)
    implementation("com.github.topjohnwu.libsu:core:6.0.0")

    implementation("dev.rikka.shizuku:api:13.0.0")
    implementation("dev.rikka.shizuku:provider:13.0.0")

    testImplementation("junit:junit:4.13.2")
}
