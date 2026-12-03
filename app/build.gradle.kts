plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.harrycodess.pills"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.harrycodess.pills"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "1.1.0"

        // ---------------------------------------------------------------
        // Live AdMob IDs, used by release builds. Debug builds swap in
        // Google's test IDs below, so testing never touches live ads.
        // ---------------------------------------------------------------
        manifestPlaceholders["admobAppId"] = "ca-app-pub-1948347222012540~2861763712"
        buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-1948347222012540/5764182667\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-1948347222012540/9534983271\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"https://pillsandsupplementsreminder.blogspot.com/2026/10/privacy-policy.html\"")
    }

    buildTypes {
        debug {
            // Google's official test IDs. Tapping live ads on your own test phone counts as an
            // invalid click and can get the AdMob account limited or suspended.
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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

ksp {
    // Room writes each database version's schema here. Commit the folder: migrations are
    // checked against it.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    implementation("androidx.fragment:fragment-ktx:1.9.1")

    testImplementation("junit:junit:4.13.2")
}
