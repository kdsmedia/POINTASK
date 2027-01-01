plugins {
    id("com.google.gms.google-services")
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val admobAppId = System.getenv("ADMOB_APP_ID") ?: "ca-app-pub-6881903056221433~4593038313"
val admobBannerId = System.getenv("ADMOB_BANNER_ID") ?: "ca-app-pub-6881903056221433/8069248895"
val admobBanner2Id = System.getenv("ADMOB_BANNER_ID_2") ?: admobBannerId
val admobRewardId = System.getenv("ADMOB_REWARD_ID") ?: "ca-app-pub-6881903056221433/8277966603"
val offerUserId = System.getenv("OFFER_USER_ID") ?: "306926"
val offerApiKey = System.getenv("OFFER_API_KEY") ?: "286eef0a2d3df7797ec47feaea3017d1"

android {
    namespace = "com.altomedia.pointask"
    compileSdk = 36
    defaultConfig {
        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "BANNER_ID", "\"$admobBannerId\"")
        buildConfigField("String", "BANNER_ID_2", "\"$admobBanner2Id\"")
        buildConfigField("String", "REWARD_ID", "\"$admobRewardId\"")
        buildConfigField("String", "OFFER_USER_ID", "\"$offerUserId\"")
        buildConfigField("String", "OFFER_API_KEY", "\"$offerApiKey\"")
        applicationId = "com.altomedia.pointask"
        minSdk = 26
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "0.25.19"
        buildConfigField("boolean", "OTA", System.getenv("OTA") ?: "true")
    }
    val store = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (store != null) create("release") {
            storeFile = file(store)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
    // Izin pasang APK hanya untuk build di luar Play Store.
    if (System.getenv("OTA") != "false") sourceSets.getByName("release").manifest.srcFile("src/ota/AndroidManifest.xml")
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-database")
    implementation("com.google.firebase:firebase-functions")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:13.1.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    testImplementation("junit:junit:4.13.2")
}
