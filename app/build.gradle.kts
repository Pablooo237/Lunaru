import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlinAndroid)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.lunaru.controlfinanciero"
  compileSdk = 35

  defaultConfig {
    applicationId = "com.lunaru.controlfinanciero"
    minSdk = 24
    targetSdk = 35
    // Overridable at build/release time: -PversionCode=10 -PversionName=1.4.1
    versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 10
    versionName = (project.findProperty("versionName") as String?) ?: "1.4.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // GitHub repository "owner/name" (public) that hosts the latest signed APK.
    // Configure with -PupdateRepo=owner/name, the UPDATE_REPO env var, or gradle.properties.
    val updateRepo = (project.findProperty("updateRepo") as String?)
      ?: System.getenv("UPDATE_REPO")
      ?: "usuario/control-financiero-releases"
    buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
  }

  // Signing credentials, read (in order) from keystore.properties (gitignored,
  // recommended), environment variables, then defaults.
  val keystorePropsFile = rootProject.file("keystore.properties")
  val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
  }
  fun signingValue(propKey: String, envKey: String, fallback: String? = null): String? =
    keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }
      ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }
      ?: fallback

  val releaseKeystoreFile = file(
    signingValue("storeFile", "KEYSTORE_PATH", "$rootDir/my-upload-key.jks")!!,
  )
  val releaseKeyAlias = signingValue("keyAlias", "KEY_ALIAS", "upload")!!

  signingConfigs {
    create("release") {
      storeFile = releaseKeystoreFile
      storePassword = signingValue("storePassword", "STORE_PASSWORD")
      keyAlias = releaseKeyAlias
      keyPassword = signingValue("keyPassword", "KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("$rootDir/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Sign release builds with the upload keystore when it is available.
      // Required so in-app updates install over the previous version (same signing key).
      if (releaseKeystoreFile.exists()) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
    debug {
      // signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlin {
    compilerOptions {
      jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }

  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      // Stub out android.* APIs (e.g. android.util.Log) so pure-logic tests
      // can exercise error paths without a device/emulator.
      isReturnDefaultValues = true
    }
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

googleServices {
  // Fail the build when google-services.json is missing (no silent passthrough).
  missingGoogleServicesStrategy = MissingGoogleServicesStrategy.ERROR
}


dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.work.runtime)
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.firebase.appcheck)
  // Play Integrity only on release; debug builds use the debug provider.
  releaseImplementation(libs.firebase.appcheck.playintegrity)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.play.services)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // App Check debug provider: prints a token in Logcat to register in the Firebase
  // console. Used for debug builds on emulators/physical test devices, where Play
  // Integrity is unavailable.
  debugImplementation(libs.firebase.appcheck.debug)
}
