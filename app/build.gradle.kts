import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Valores que cambian de un equipo a otro (dirección del servidor, clave de Google) se leen de local.properties, que no se sube a Git.
val local = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}

android {
    namespace = "com.techlink.tecsup"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.techlink.tecsup"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Client ID "Web" de Google (el mismo GOOGLE_CLIENT_ID del backend). Se define en local.properties: GOOGLE_CLIENT_ID=...
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${local.getProperty("GOOGLE_CLIENT_ID", "")}\"")
    }

    buildTypes {
        debug {
            // Emulador: 10.0.2.2 es la laptop. Celular real: API_URL=http://<IP de la laptop>:8080 en local.properties.
            buildConfigField("String", "API_URL", "\"${local.getProperty("API_URL", "http://10.0.2.2:8080")}\"")
        }
        release {
            // En producción: la dirección https real del servidor.
            buildConfigField("String", "API_URL", "\"${local.getProperty("API_URL_RELEASE", "https://api.techlink.example")}\"")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)
    implementation(libs.androidx.work)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
// Con un celular conectado por USB, la app llega al servidor de la laptop por un "puente" (adb reverse) que se pierde cada vez
// que se reinicia adb o se desconecta el cable. Esta tarea lo vuelve a crear cada vez que se instala la app (botón Run),
// así ya no hay que hacerlo a mano. Solo actúa si API_URL apunta a localhost; si no hay celular, no pasa nada.
val urlDeLaApi: String = local.getProperty("API_URL", "http://10.0.2.2:8080")
val puertoDeLaApi: String = urlDeLaApi.substringAfter("//").substringAfter(":", "8080").takeWhile { it.isDigit() }.ifEmpty { "8080" }
val rutaDeAdb: String? = local.getProperty("sdk.dir")?.let {
    File(it, "platform-tools/adb" + if (System.getProperty("os.name").startsWith("Windows")) ".exe" else "").takeIf { f -> f.exists() }?.absolutePath
}
val usaPuente = urlDeLaApi.contains("localhost") || urlDeLaApi.contains("127.0.0.1")

val puenteConLaptop = tasks.register("puenteConLaptop") {
    group = "techlink"
    description = "Crea el puente adb reverse hacia el servidor de la laptop"
    val adb = rutaDeAdb
    val puerto = puertoDeLaApi
    val activo = usaPuente
    doLast {
        if (activo && adb != null) {
            runCatching { ProcessBuilder(adb, "reverse", "tcp:$puerto", "tcp:$puerto").redirectErrorStream(true).start().waitFor() }
        }
    }
}
tasks.configureEach {
    if (name == "installDebug") finalizedBy(puenteConLaptop)
}
