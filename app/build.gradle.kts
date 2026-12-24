import java.util.Locale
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
        versionCode = (project.findProperty("versionCodeOverride") as String?)?.toIntOrNull() ?: 10300
        versionName = (project.findProperty("versionNameOverride") as String?) ?: "1.3"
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
        create("online") {
            dimension = "distribution"
            if (devTestSuffix != null) applicationIdSuffix = devTestSuffix
            if (devTestTag != null) manifestPlaceholders["appLabel"] = "ST Online $devTestTag"
            // Keep online APK within the 3.50 MiB budget by targeting arm64-v8a only.
            ndk {
                abiFilters.clear()
                abiFilters += "arm64-v8a"
            }
            buildConfigField("boolean", "IS_OFFLINE_BUILD", "false")
            buildConfigField("boolean", "IS_FOSS_BUILD", "false")
            buildConfigField("String", "BUILD_TIER", "\"online\"")
            buildConfigField("boolean", "HAS_BUNDLED_GLIDE", "false")
            buildConfigField("boolean", "HAS_BUNDLED_APPLE_EMOJI", "false")
            buildConfigField("boolean", "HAS_BUNDLED_NEURAL_MODEL", "false")
            buildConfigField("boolean", "HAS_BUNDLED_PRO_NEURAL_MODELS", "false")
        }
        create("foss") {
            dimension = "distribution"
            if (devTestSuffix != null) applicationIdSuffix = devTestSuffix
            if (devTestTag != null) manifestPlaceholders["appLabel"] = "ST FOSS $devTestTag"
            buildConfigField("boolean", "IS_OFFLINE_BUILD", "false")
            buildConfigField("boolean", "IS_FOSS_BUILD", "true")
            buildConfigField("String", "BUILD_TIER", "\"foss\"")
            buildConfigField("boolean", "HAS_BUNDLED_GLIDE", "true")
            buildConfigField("boolean", "HAS_BUNDLED_APPLE_EMOJI", "false")
            buildConfigField("boolean", "HAS_BUNDLED_NEURAL_MODEL", "true")
            buildConfigField("boolean", "HAS_BUNDLED_PRO_NEURAL_MODELS", "true")
        }
        create("offlineLite") {
            dimension = "distribution"
            applicationIdSuffix = (devTestSuffix ?: "") + ".offlinelite"
            if (devTestTag != null) manifestPlaceholders["appLabel"] = "ST Lite $devTestTag"
            buildConfigField("boolean", "IS_OFFLINE_BUILD", "true")
            buildConfigField("boolean", "IS_FOSS_BUILD", "false")
            buildConfigField("String", "BUILD_TIER", "\"offline_lite\"")
            buildConfigField("boolean", "HAS_BUNDLED_GLIDE", "true")
            buildConfigField("boolean", "HAS_BUNDLED_APPLE_EMOJI", "false")
            buildConfigField("boolean", "HAS_BUNDLED_NEURAL_MODEL", "true")
            buildConfigField("boolean", "HAS_BUNDLED_PRO_NEURAL_MODELS", "true")
        }
        create("offlineFull") {
            dimension = "distribution"
            applicationIdSuffix = (devTestSuffix ?: "") + ".offlinefull"
            if (devTestTag != null) manifestPlaceholders["appLabel"] = "ST Full $devTestTag"
            buildConfigField("boolean", "IS_OFFLINE_BUILD", "true")
            buildConfigField("boolean", "IS_FOSS_BUILD", "false")
            buildConfigField("String", "BUILD_TIER", "\"offline_full\"")
            buildConfigField("boolean", "HAS_BUNDLED_GLIDE", "true")
            buildConfigField("boolean", "HAS_BUNDLED_APPLE_EMOJI", "true")
            buildConfigField("boolean", "HAS_BUNDLED_NEURAL_MODEL", "true")
            buildConfigField("boolean", "HAS_BUNDLED_PRO_NEURAL_MODELS", "true")
        }
    }

    buildTypes {
        release {
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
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
    val enableNativeWhisper = (enableNativeWhisperProp ?: (isCiBuild || hasLocalNdk)) && cmakeFile.isFile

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
        getByName("foss").apply {
            java.srcDir("src/offline/java")
            assets.srcDir("src/offlineLite/assets")
            assets.srcDir("src/offlineModels/assets")
        }
        getByName("offlineLite").apply {
            java.srcDir("src/offline/java")
            assets.srcDir("src/offlineLite/assets")
            assets.srcDir("src/offlineModels/assets")
        }
        getByName("offlineFull").apply {
            java.srcDir("src/offline/java")
            assets.srcDir("src/offline/assets")
            assets.srcDir("src/offlineModels/assets")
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

androidComponents {
    onVariants(selector().withFlavor("distribution" to "online")) { variant ->
        variant.packaging.jniLibs.excludes.add("**/libonnxruntime*.so")
        variant.packaging.resources.excludes.addAll(
            "**/baseline.prof",
            "**/baseline.profm",
        )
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

tasks.register("verifyOnlineApkSize") {
    group = "verification"
    description = "Fails if onlineRelease APK exceeds the ~3.5 MB size budget."
    dependsOn("assembleOnlineRelease")
    doLast {
        val apkDir = layout.buildDirectory.dir("outputs/apk/online/release").get().asFile
        val apk = apkDir.listFiles()?.firstOrNull { it.extension == "apk" }
            ?: error("onlineRelease APK not found in $apkDir")
        val sizeBytes = apk.length()
        val maxBytes = 3_670_016L // 3.5 MiB
        val sizeMb = String.format(Locale.US, "%.2f", sizeBytes / (1024.0 * 1024.0))
        println("onlineRelease APK: ${apk.name} = $sizeMb MiB ($sizeBytes bytes)")
        if (sizeBytes > maxBytes) {
            error("onlineRelease APK ($sizeMb MiB) exceeded 3.50 MiB budget!")
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    // online flavor excludes baseline.prof/baseline.profm to stay within its 3.50 MiB budget.
    "fossImplementation"("androidx.profileinstaller:profileinstaller:1.4.1")
    "offlineLiteImplementation"("androidx.profileinstaller:profileinstaller:1.4.1")
    "offlineFullImplementation"("androidx.profileinstaller:profileinstaller:1.4.1")
    "fossImplementation"("androidx.media3:media3-exoplayer:1.5.1")
    "offlineLiteImplementation"("androidx.media3:media3-exoplayer:1.5.1")
    "offlineFullImplementation"("androidx.media3:media3-exoplayer:1.5.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")


    testImplementation("junit:junit:4.13.2")
}
