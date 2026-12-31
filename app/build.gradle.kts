plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.atelier.cards"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.atelier.cards"
        minSdk = 26
        targetSdk = 35
        manifestPlaceholders["appLabel"] = "纸牌 · Atelier"
        versionCode = 8
        versionName = "2.5.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        // Install next to a build signed on another workstation.
        create("preview") {
            initWith(getByName("debug"))
            matchingFallbacks += "debug"
            applicationIdSuffix = ".preview"
            manifestPlaceholders["appLabel"] = "纸牌 · 体验版"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}

// A stable, easy-to-find installable artifact even when intermediate outputs are redirected.
tasks.matching { it.name == "assembleDebug" }.configureEach {
    doLast {
        project.copy {
            from(layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") }
            into(rootProject.layout.projectDirectory.dir("dist"))
            rename("app-debug.apk", "AtelierCards-debug.apk")
        }
    }
}
