import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// signing/ 폴더는 저장소에 없다. 있으면 그 키로, 없으면 이 컴퓨터의 디버그 키로 서명한다.
val signingDir = rootProject.file("signing")
val signingPassword: String? = signingDir.resolve("signing.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use(::load) }.getProperty("password") }

android {
    namespace = "com.minhwa.studio"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.minhwa.studio"
        minSdk = 28
        targetSdk = 35
        versionCode = 6
        versionName = "0.4.2"
    }

    signingConfigs {
        // 서명이 매번 같아야 기존 데이터를 지우지 않고 업데이트 설치가 된다.
        if (signingPassword != null) create("fixed") {
            storeFile = signingDir.resolve("minhwa.keystore")
            storePassword = signingPassword
            keyAlias = "minhwa"
            keyPassword = signingPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("fixed") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // -PshotDir=<폴더>를 주면 테스트가 화면 캡처를 남긴다.
        unitTests.all { test ->
            test.maxParallelForks = 3
            findProperty("shotDir")?.let { test.systemProperty("shotDir", it) }
        }
    }
}

// DB 구조 기록. 나중에 항목을 추가할 때 기존 데이터를 유지하는 마이그레이션에 필요하다.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

// 두 빌드가 같은 구조 파일을 동시에 쓰면 깨지므로 차례로 실행한다.
tasks.matching { it.name == "kspReleaseKotlin" }.configureEach { mustRunAfter("kspDebugKotlin") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("io.coil-kt:coil-compose:2.7.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
