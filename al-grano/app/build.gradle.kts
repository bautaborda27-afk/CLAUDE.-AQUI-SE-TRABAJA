import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// La firma vive fuera del repo (es público). Ver README.
val firma = Properties().apply {
    val f = rootProject.file("firma.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// El motor de voz no está en Maven. Se baja una vez y se comprueba que sea el correcto.
val sherpa = file("libs/sherpa-onnx-2.0.4.aar")
if (!sherpa.exists()) {
    sherpa.parentFile.mkdirs()
    val b = uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-2.0.4.aar").toURL().openStream().use { it.readBytes() }
    val suma = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    check(suma == "1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc") { "El motor de voz bajó dañado" }
    sherpa.writeBytes(b)
}

android {
    namespace = "app.algrano"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "app.algrano"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        // Los modelos de IA necesitan un teléfono de 64 bits. Para el emulador: -Pabis=x86_64
        ndk { abiFilters += ((project.findProperty("abis") as String?) ?: "arm64-v8a").split(",") }
    }

    signingConfigs {
        if (firma.isNotEmpty()) create("propia") {
            storeFile = rootProject.file(firma.getProperty("archivo"))
            storePassword = firma.getProperty("clave")
            keyAlias = firma.getProperty("alias")
            keyPassword = firma.getProperty("clave")
        }
    }

    buildTypes {
        debug { applicationIdSuffix = ".prueba" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("propia")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    packaging {
        // La app usa solo la puerta de entrada para Java del motor de voz.
        jniLibs.excludes += listOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
        // Tablas de criptografía que trae la librería de PDF y acá no se usan.
        resources.excludes += "org/bouncycastle/pqc/**"
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.maxHeapSize = "2g"
            it.systemProperty("roborazzi.test.record", "true")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            for (k in listOf("modelos", "muestra", "modo")) project.findProperty(k)?.let { v -> it.systemProperty("algrano.$k", v) }
            project.findProperty("modelos")?.let { v -> it.jvmArgs("-Djava.library.path=$v"); it.testLogging.showStandardStreams = true }
            // La versión de escritorio de LiteRT-LM pide Java 25: -Pjava25=/ruta/al/jdk
            project.findProperty("java25")?.let { v -> it.executable = "$v/bin/java" }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation(files(sherpa))
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver3:5.5.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.85.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.85.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Para probar el camino completo en la compu, con los modelos de verdad (ver PruebaReal).
configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach { exclude(module = "litertlm-android") }
dependencies { testRuntimeOnly("com.google.ai.edge.litertlm:litertlm-jvm:0.21.0") }
