import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// google-services.json кладёт Firebase Console (Project settings → Your apps).
// Плагин подключается только когда файл на месте: без него приложение
// собирается и работает, просто аналитика выключена (см. Analytics.kt).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Адрес Firebase Hosting с расписанием. Задаётся в local.properties:
//   scheduleBaseUrl=https://<project>.web.app
// Файл в git не попадает; пустое значение выключает обновление по сети.
val scheduleBaseUrl: String = run {
    val local = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.isFile) file.inputStream().use { load(it) }
    }
    (local.getProperty("scheduleBaseUrl")
        ?: providers.gradleProperty("scheduleBaseUrl").orNull
        ?: "").trim()
}

// Ключ подписи и пароли — в keystore.properties (в git не попадает):
//   storeFile=C:/x/pets/keys/upload-keystore.jks
//   storePassword=…
//   keyAlias=upload
//   keyPassword=…
// Без файла проект собирается, но release остаётся неподписанным.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}

android {
    namespace = "by.azarkevich.minibustaxi.chertyazh"
    compileSdk = 36

    defaultConfig {
        applicationId = "by.azarkevich.minibustaxi.chertyazh"
        minSdk = 26
        // Google Play с 31.08.2026 принимает новые приложения только с API 36.
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "SCHEDULE_BASE_URL", "\"$scheduleBaseUrl\"")
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        // Экран «О приложении» показывает BuildConfig.VERSION_NAME.
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // Аналитика использования. Без google-services.json FirebaseApp не
    // инициализируется, и Analytics.kt превращается в no-op.
    // 33.x — последняя ветка, собранная под Kotlin 2.0: более новые BOM
    // притаскивают play-services-measurement с метаданными Kotlin 2.4,
    // которые здешний компилятор (2.0.21) не читает.
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-analytics")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
