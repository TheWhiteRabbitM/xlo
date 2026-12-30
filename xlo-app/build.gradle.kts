import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties

plugins {
    id("polkadotapp.android.application")
    id("polkadotapp.android.compose")
    id("polkadotapp.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

val localProperties = gradleLocalProperties(rootDir, providers)

android {
    namespace = "app.xlo.android"

    defaultConfig {
        applicationId = "app.xlo.android"
        versionCode = 2
        versionName = "0.1.0-beta.2"
    }

    signingConfigs {
        create("dev") {
            storeFile = file(localProperties.readSecretOrNull("DEV_KEYSTORE_FILE") ?: "../develop_key.jks")
            keyPassword = localProperties.readSecretOrDefault("CI_KEYSTORE_KEY_PASS", "")
            keyAlias = localProperties.readSecretOrDefault("CI_KEYSTORE_KEY_ALIAS", "")
            storePassword = localProperties.readSecretOrDefault("CI_KEYSTORE_PASS", "")
        }
        create("release") {
            storeFile = file(localProperties.readSecretOrNull("XLO_RELEASE_KEYSTORE_FILE") ?: "../xlo_release_key.jks")
            keyPassword = localProperties.readSecretOrDefault("XLO_RELEASE_KEYSTORE_PASS", "")
            keyAlias = "xlo"
            storePassword = localProperties.readSecretOrDefault("XLO_RELEASE_KEYSTORE_PASS", "")
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("dev")
            applicationIdSuffix = ".debug"
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    // One small APK for each kind of phone, as SayLo does.
    if (providers.gradleProperty("xlo.splitAbi").isPresent) {
        splits.abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.maxHeapSize = "1536m"
            it.systemProperty("xlo.screenshots", layout.buildDirectory.dir("screenshots").get().asFile.path)
        }
    }
}

dependencies {
    implementation(project(":common"))
    implementation(project(":design"))
    implementation(project(":chains"))
    implementation(project(":database"))
    implementation(project(":feature:posts:api"))
    implementation(project(":feature:posts:impl"))
    implementation(project(":feature:statement-store:impl"))
    implementation(project(":feature:dotns-gateway:impl"))
    implementation(project(":tools:ipfs:api"))
    implementation(project(":tools:remoteconfig:impl"))

    implementation(libs.androidx.work.runtime)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.bundles.androidx.media3)
    implementation(libs.coil.gif)
    implementation(libs.coil.video)
    implementation(libs.telephoto.zoomable.image.coil)

    testImplementation(libs.junit)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.android.compiler)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
