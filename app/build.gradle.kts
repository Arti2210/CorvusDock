import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val keystorePropertiesPath: String? = System.getenv("CORVUSDOCK_KEYSTORE_PROPERTIES")
val releaseProperties = Properties()
val releaseConfigError: String? = run {
    val path = keystorePropertiesPath
    if (path.isNullOrBlank()) {
        "Для release потрібна змінна середовища CORVUSDOCK_KEYSTORE_PROPERTIES " +
            "із шляхом до файлу з storeFile, storePassword, keyAlias, keyPassword."
    } else {
        val propertiesFile = file(path)
        if (!propertiesFile.isFile) {
            "Файл ключа за CORVUSDOCK_KEYSTORE_PROPERTIES не знайдено: $path"
        } else {
            propertiesFile.inputStream().use { releaseProperties.load(it) }
            val missing = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
                .filter { releaseProperties.getProperty(it).isNullOrBlank() }
            if (missing.isNotEmpty()) {
                "У файлі ключа бракує полів: ${missing.joinToString()}"
            } else {
                null
            }
        }
    }
}

fun resolveStoreFile(rawPath: String): File {
    val direct = file(rawPath)
    if (direct.isAbsolute || direct.exists()) return direct
    val directory = file(keystorePropertiesPath!!).parentFile ?: return direct
    return directory.resolve(rawPath)
}

val releaseStoreFile: File? = if (releaseConfigError == null) {
    val resolved = resolveStoreFile(releaseProperties.getProperty("storeFile"))
    if (resolved.isFile) resolved else null
} else {
    null
}
val releaseStoreError: String? = when {
    releaseConfigError != null -> releaseConfigError
    releaseStoreFile == null -> "Файл сховища ключів за storeFile не знайдено."
    else -> null
}

android {
    namespace = "ua.corvus.dock"
    compileSdk = 37

    defaultConfig {
        applicationId = "ua.corvus.dock"
        minSdk = 33
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
    }

    signingConfigs {
        if (releaseStoreError == null) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseProperties.getProperty("storePassword")
                keyAlias = releaseProperties.getProperty("keyAlias")
                keyPassword = releaseProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (releaseStoreError == null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.junit)
}

tasks.matching { it.name == "packageRelease" }.configureEach {
    doFirst {
        val error = releaseStoreError
        if (error != null) {
            throw GradleException(error)
        }
    }
}
