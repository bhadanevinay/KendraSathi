import java.util.Properties
import java.net.URI
import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")
val localConfig = Properties().apply {
    val configFile = rootProject.file("local.properties")
    if (configFile.exists()) configFile.inputStream().use { load(it) }
}
val apiUrl = providers.gradleProperty("BACKEND_URL").orNull ?: localConfig.getProperty("backend.url", "https://YOUR-SERVICE.onrender.com/")
val detectedWebClient = runCatching {
    val clients = (JsonSlurper().parse(file("google-services.json")) as Map<*, *>)["client"] as List<*>
    clients.asSequence().map { it as Map<*, *> }
        .flatMap { ((it["oauth_client"] as? List<*>) ?: emptyList<Any>()).asSequence() }
        .map { it as Map<*, *> }.firstOrNull { it["client_type"].toString() == "3" }?.get("client_id")?.toString().orEmpty()
}.getOrDefault("")
val webClient = providers.gradleProperty("GOOGLE_WEB_CLIENT_ID").orNull ?: localConfig.getProperty("google.webClientId")?.takeIf { it.isNotBlank() } ?: detectedWebClient
android {
    namespace = "in.kendrasathi.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "in.kendrasathi.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BACKEND_URL", "\"${apiUrl.trimEnd('/')}/\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$webClient\"")
        buildConfigField("boolean", "FIREBASE_CONFIGURED", file("google-services.json").exists().toString())
    }
    buildFeatures { compose = true; buildConfig = true }
    bundle { language { enableSplit = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17; isCoreLibraryDesugaringEnabled = true }
    kotlinOptions { jvmTarget = "17" }
    buildTypes {
        debug {
            providers.gradleProperty("LOCAL_BACKEND_URL").orNull?.let { value ->
                val uri = URI(value)
                require(uri.scheme == "http" && uri.host == "127.0.0.1" && uri.port in 1..65535 && uri.userInfo == null && uri.query == null && uri.fragment == null && uri.path in listOf("", "/")) {
                    "LOCAL_BACKEND_URL must be an HTTP loopback URL such as http://127.0.0.1:10000/"
                }
                buildConfigField("String", "BACKEND_URL", "\"${value.trimEnd('/')}/\"")
            }
        }
        release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("com.google.dagger:hilt-android:2.56.2")
    ksp("com.google.dagger:hilt-compiler:2.56.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
