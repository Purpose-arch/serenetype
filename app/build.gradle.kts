import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingProp(propKey: String, envKey: String): String? {
    return keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }
}

val releaseStorePath = signingProp("storeFile", "SERENETYPE_KEYSTORE_PATH")
val releaseStorePassword = signingProp("storePassword", "SERENETYPE_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingProp("keyAlias", "SERENETYPE_KEY_ALIAS")
val releaseKeyPassword = signingProp("keyPassword", "SERENETYPE_KEY_PASSWORD")
val hasReleaseKeystore = releaseStorePath != null &&
    file(releaseStorePath).exists() &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

android {
    namespace = "com.serenetype.keyboard"
    compileSdk = 35

    val devTestSuffix = (project.findProperty("devTestSuffix") as String?)?.trim()?.takeIf { it.isNotEmpty() }
    val devTestTag = (project.findProperty("devTestTag") as String?)?.trim()?.takeIf { it.isNotEmpty() }

    defaultConfig {
        applicationId = "com.serenetype.keyboard"
        minSdk = 26
        targetSdk = 35
        versionCode = (project.findProperty("versionCodeOverride") as String?)?.toIntOrNull() ?: 10400
        versionName = (project.findProperty("versionNameOverride") as String?) ?: "1.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("en", "ru", "uk")
        manifestPlaceholders["appLabel"] = "@string/app_name"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(requireNotNull(releaseStorePath))
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("standard") {
            dimension = "distribution"
            if (devTestSuffix != null) applicationIdSuffix = devTestSuffix
            if (devTestTag != null) manifestPlaceholders["appLabel"] = "ST $devTestTag"
            buildConfigField("boolean", "IS_OFFLINE_BUILD", "false")
            buildConfigField("String", "BUILD_TIER", "\"standard\"")
            buildConfigField("boolean", "HAS_BUNDLED_GLIDE", "true")
            buildConfigField("boolean", "HAS_BUNDLED_APPLE_EMOJI", "false")
            buildConfigField("boolean", "HAS_BUNDLED_NEURAL_MODEL", "true")
            buildConfigField("boolean", "HAS_BUNDLED_PRO_NEURAL_MODELS", "true")
        }
        create("offline") {
            dimension = "distribution"
            applicationIdSuffix = (devTestSuffix ?: "") + ".offline"
            if (devTestTag != null) manifestPlaceholders["appLabel"] = "ST Offline $devTestTag"
            buildConfigField("boolean", "IS_OFFLINE_BUILD", "true")
            buildConfigField("String", "BUILD_TIER", "\"offline\"")
            buildConfigField("boolean", "HAS_BUNDLED_GLIDE", "true")
            buildConfigField("boolean", "HAS_BUNDLED_APPLE_EMOJI", "true")
            buildConfigField("boolean", "HAS_BUNDLED_NEURAL_MODEL", "true")
            buildConfigField("boolean", "HAS_BUNDLED_PRO_NEURAL_MODELS", "true")
        }
    }

    val requireReleaseSigning = (project.findProperty("requireReleaseSigning") as String?)?.toBooleanStrictOrNull() == true

    buildTypes {
        release {
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            } else if (requireReleaseSigning) {
                throw org.gradle.api.GradleException(
                    "Release keystore is required when -PrequireReleaseSigning=true. " +
                        "Provide keystore.properties or SERENETYPE_KEYSTORE_* env vars."
                )
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            vcsInfo {
                include = false
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    val enableNativeWhisperProp = project.findProperty("enableNativeWhisper")?.toString()?.toBooleanStrictOrNull()
    val localProps = Properties().apply {
        val lp = rootProject.file("local.properties")
        if (lp.exists()) lp.inputStream().use { load(it) }
    }
    val sdkDir = localProps.getProperty("sdk.dir")
        ?: System.getenv("ANDROID_HOME")
        ?: System.getenv("ANDROID_SDK_ROOT")
        ?: "/opt/homebrew/share/android-commandlinetools"
    fun isValidNdkDir(path: String?): Boolean =
        !path.isNullOrBlank() && file("$path/source.properties").isFile

    val hasLocalNdk = isValidNdkDir(localProps.getProperty("ndk.dir")) ||
        isValidNdkDir(System.getenv("ANDROID_NDK_HOME")) ||
        isValidNdkDir(System.getenv("ANDROID_NDK_ROOT")) ||
        file("$sdkDir/ndk").let { dir ->
            dir.isDirectory && (dir.listFiles()?.any { d -> d.isDirectory && file("${d.absolutePath}/source.properties").isFile } == true)
        }
    val isCiBuild = System.getenv("CI")?.equals("true", ignoreCase = true) == true
    val cmakeFile = file("src/main/cpp/CMakeLists.txt")
    val enableNativeWhisper = (enableNativeWhisperProp ?: false) && cmakeFile.isFile

    if (enableNativeWhisper) {
        externalNativeBuild {
            cmake {
                path = cmakeFile
                version = "3.22.1"
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("standard").apply {
            java.srcDir("src/offline/java")
            assets.srcDir("src/offline/assets")
            assets.srcDir("src/offlineModels/assets")
        }
        getByName("offline").apply {
            assets.srcDir("src/offlineModels/assets")
            assets.srcDir("src/offlineEmoji/assets")
        }
        val includeExternalTests = project.findProperty("includeExternalTests")?.toString()?.toBooleanStrictOrNull() == true
        val externalTestDir = rootProject.file("../ALLSIDEDTESTFORT9SERENETYPE/src/test/java")
        if (includeExternalTests && externalTestDir.isDirectory) {
            getByName("test").java.srcDir(externalTestDir)
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/*.version",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "kotlin/**/*.kotlin_builtins",
                "kotlin-tooling-metadata.json",
                "META-INF/*.kotlin_module",
                "META-INF/INDEX.LIST",
                "META-INF/DEPENDENCIES",
                "META-INF/androidx.*",
                "META-INF/com.google.*",
                "**/*.proto",
                "DebugProbesKt.bin"
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

composeCompiler {
    if (project.findProperty("composeReports")?.toString()?.toBoolean() == true) {
        reportsDestination = layout.buildDirectory.dir("compose_compiler")
        metricsDestination = layout.buildDirectory.dir("compose_compiler")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
