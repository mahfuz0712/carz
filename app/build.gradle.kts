import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

// Name and version come only from the root metadata.json.
val metadata = ProjectMetadata.parse(
    providers.fileContents(rootProject.layout.projectDirectory.file("metadata.json")).asText.get()
)

// Signing values come from the environment; nothing secret lives in the repository.
fun env(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }

base {
    archivesName.set("${metadata.slug}-${metadata.version}")
}

android {
    namespace = "com.mux.carz"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mux.carz"
        minSdk = 26
        targetSdk = 36
        versionCode = metadata.versionCode
        versionName = metadata.version
        resValue("string", "app_name", metadata.name)
    }

    val releaseStore = env("CARZ_KEYSTORE_FILE")
    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = env("CARZ_KEYSTORE_PASSWORD")
                keyAlias = env("CARZ_KEY_ALIAS")
                keyPassword = env("CARZ_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Without a keystore the APK is left unsigned and named "-unsigned".
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    testImplementation(libs.junit)
}
