plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.gms.google.services)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.example.theotokos"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mariam.theotokos"
        minSdk = 24
        targetSdk = 35
        versionCode = 20
        versionName = "2.0"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            isShrinkResources = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
    }
    buildToolsVersion = "35.0.0"
}

dependencies {
    implementation(platform(libs.firebase.bom))

    implementation(libs.firebase.database)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.messaging)
    implementation(libs.material.v190)
    implementation(libs.hilt.android)
    annotationProcessor(libs.hilt.compiler)

    implementation(libs.flexbox)

    implementation(libs.core)
    implementation(libs.zxing.android.embedded)
//    implementation(libs.android.pdf.viewer.v320beta1)
    implementation(libs.guava)
    implementation(libs.gson)
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.gridlayout)
    implementation(libs.preference)
    implementation(libs.circleindicator)
    implementation(libs.viewpager2)
    implementation(libs.github.glide)
    annotationProcessor(libs.compiler)
    implementation(libs.picasso)
    implementation(libs.androidsvg)
    implementation (libs.exoplayer)
    implementation (libs.exoplayer.core)
    implementation (libs.exoplayer.dash)
    implementation (libs.exoplayer.ui)
    implementation(libs.cardview)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    implementation(libs.work.runtime.v271)
}
