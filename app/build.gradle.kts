import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.lumanav.navigation"
    minSdk = 24
    targetSdk = 36
    // Unit-test manifests do not receive the Secrets plugin's variant values.
    // Real APK variants are overwritten by the plugin; CI verifies the result.
    manifestPlaceholders["MAPS_API_KEY"] = "DEFAULT_API_KEY"
    val otaVersionCode = providers.environmentVariable("LUMANAV_VERSION_CODE").orNull?.toIntOrNull() ?: 1
    versionCode = otaVersionCode.coerceAtLeast(1)
    versionName = providers.environmentVariable("LUMANAV_VERSION_NAME").orNull
      ?.takeIf { it.matches(Regex("[0-9]+[.][0-9]+[.][0-9]+")) }
      ?: "1.0.$otaVersionCode"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("KEYSTORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file(System.getenv("KEYSTORE_PATH") ?: "${rootDir}/debug.keystore")
      storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "android"
      keyAlias = System.getenv("KEY_ALIAS") ?: "androiddebugkey"
      keyPassword = System.getenv("KEY_PASSWORD") ?: "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      // Use the persistent release key when configured; otherwise allow a bootstrap/debug-signed APK.
      signingConfig = if (
        System.getenv("KEYSTORE_PATH") != null &&
        System.getenv("KEYSTORE_PASSWORD") != null &&
        System.getenv("KEY_ALIAS") != null &&
        System.getenv("KEY_PASSWORD") != null
      ) signingConfigs.getByName("release") else signingConfigs.getByName("debugConfig")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Real keys are supplied locally or by CI and never checked in.
secrets {
  propertiesFileName = "secrets.properties"
  defaultPropertiesFileName = "local.defaults.properties"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Package the exact vendor notices from the pinned SDK, rather than copying
// notices from a different SDK version. Resolves only at task execution time.
val navigationNotices by configurations.creating { isTransitive = false }
dependencies {
  navigationNotices("com.google.android.libraries.navigation:navigation:7.9.1@aar")
}
abstract class CollectNavigationNotices : DefaultTask() {
  @get:InputFiles abstract val sdkArchives: ConfigurableFileCollection
  @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

  @TaskAction fun collect() {
    val destination = outputDirectory.get().dir("google-navigation").asFile
    destination.deleteRecursively()
    destination.mkdirs()
    ZipFile(sdkArchives.singleFile).use { archive ->
      val entries = archive.entries().asSequence().filter { !it.isDirectory }.toList()
      val notices = entries.filter {
        it.name.substringAfterLast('/').uppercase() in setOf("NOTICE", "NOTICE.TXT", "LICENSES.TXT", "LICENSE.TXT")
      }
      check(notices.isNotEmpty()) { "Navigation SDK attribution files missing from AAR; inspect vendor packaging before release." }
      notices.forEachIndexed { index, entry ->
        archive.getInputStream(entry).use { input ->
          destination.resolve("${index}-${entry.name.substringAfterLast('/')}").outputStream().use { input.copyTo(it) }
        }
      }
    }
  }
}
val collectNavigationNotices = tasks.register<CollectNavigationNotices>("collectNavigationNotices") {
  sdkArchives.from(navigationNotices)
  outputDirectory.set(layout.buildDirectory.dir("generated/navigationNotices"))
}
androidComponents.onVariants { variant ->
  variant.sources.assets?.addGeneratedSourceDirectory(collectNavigationNotices) { it.outputDirectory }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
  implementation("com.google.android.libraries.navigation:navigation:7.9.1")
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation("androidx.palette:palette-ktx:1.0.0")
  implementation("com.airbnb.android:lottie-compose:6.6.7")
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.maplibre.android)
  implementation("androidx.car.app:app:1.7.0")
  implementation("androidx.car.app:app-projected:1.7.0")
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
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
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

// Navigation SDK supplies its own Google map implementation.
configurations.configureEach {
  exclude(group = "com.google.android.gms", module = "play-services-maps")
}

