import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.room)
}

// O plugin google-services só é aplicado quando o ficheiro de configuração existe,
// para que o CI e quem clona o repositório consigam compilar sem segredos.
if (file("google-services.json").exists()) {
  apply(plugin = libs.plugins.google.services.get().pluginId)
}

val appId: String = providers.gradleProperty("app.applicationId").getOrElse("ao.gfree.criancasaude")

kotlin {
  androidTarget {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
  }

  listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
      baseName = "ComposeApp"
      isStatic = true
    }
  }

  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
    optIn.addAll(
      "kotlin.time.ExperimentalTime",
      "kotlin.uuid.ExperimentalUuidApi",
      "kotlin.io.encoding.ExperimentalEncodingApi",
      "kotlinx.cinterop.ExperimentalForeignApi",
      "androidx.compose.material3.ExperimentalMaterial3Api",
    )
  }

  sourceSets {
    commonMain.dependencies {
      implementation(compose.runtime)
      implementation(compose.foundation)
      implementation(compose.material3)
      implementation(compose.materialIconsExtended)
      implementation(compose.ui)
      implementation(compose.components.resources)
      implementation(libs.lifecycle.viewmodel.compose)
      implementation(libs.lifecycle.runtime.compose)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.serialization.json)
      implementation(libs.kotlinx.datetime)
      implementation(libs.room.runtime)
      implementation(libs.sqlite.bundled)
      implementation(libs.gitlive.auth)
      implementation(libs.gitlive.firestore)
      implementation(libs.gitlive.functions)
    }
    commonTest.dependencies {
      implementation(kotlin("test"))
      implementation(libs.kotlinx.coroutines.test)
    }
    androidMain.dependencies {
      implementation(compose.preview)
      implementation(libs.androidx.activity.compose)
      implementation(libs.androidx.biometric)
      implementation(libs.androidx.fragment)
      implementation(libs.androidx.work.runtime)
      implementation(libs.androidx.credentials)
      implementation(libs.androidx.credentials.play.services)
      implementation(libs.googleid)
      implementation(libs.kotlinx.coroutines.android)
      implementation(project.dependencies.platform(libs.firebase.bom))
      implementation(libs.firebase.appcheck.playintegrity)
      implementation(libs.firebase.auth)
    }
  }
}

android {
  namespace = "ao.gfree.criancasaude"
  compileSdk = 36

  defaultConfig {
    applicationId = appId
    minSdk = 26
    targetSdk = 36
    versionCode = 2
    versionName = "2.0.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH")
      if (keystorePath != null) {
        storeFile = file(keystorePath)
        storePassword = System.getenv("STORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
        keyPassword = System.getenv("KEY_PASSWORD")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (System.getenv("KEYSTORE_PATH") != null) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
    debug {
      applicationIdSuffix = ".debug"
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures { buildConfig = true }

  lint {
    abortOnError = false
    checkReleaseBuilds = false
  }

  packaging {
    resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
  }
}

dependencies {
  // O fornecedor de depuração do App Check nunca entra na build de release.
  debugImplementation(platform(libs.firebase.bom))
  debugImplementation(libs.firebase.appcheck.debug)
  add("kspAndroid", libs.room.compiler)
  add("kspIosArm64", libs.room.compiler)
  add("kspIosSimulatorArm64", libs.room.compiler)
  testImplementation(libs.junit)
}

room {
  schemaDirectory("$projectDir/schemas")
}
