plugins { id("com.android.application") }
android {
 namespace = "ru.nanospora.evabag"
 buildToolsVersion = "37.0.0"
 compileSdk { version = release(37) { minorApiLevel = 1 } }
 defaultConfig {
  applicationId = "ru.nanospora.evabag"
  minSdk = 31
  targetSdk = 34
  versionCode = 29
  versionName = "1.0.17"

 }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
}
dependencies {
 implementation(fileTree("libs") { include("*.jar") })
 implementation("com.google.mlkit:translate:17.0.3")
 constraints {
  implementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.21")
  implementation("androidx.annotation:annotation:1.9.1")
  implementation("androidx.core:core:1.18.0")
  implementation("androidx.core:core-ktx:1.18.0")
  implementation("androidx.activity:activity:1.13.0")
  implementation("androidx.savedstate:savedstate:1.5.0")
  implementation("androidx.collection:collection-jvm:1.6.0")
  implementation("androidx.collection:collection:1.6.0")
  implementation("androidx.emoji2:emoji2:1.7.0")
  implementation("androidx.emoji2:emoji2-views-helper:1.7.0")
  implementation("androidx.compose.runtime:runtime-annotation:1.13.0")
  implementation("androidx.lifecycle:lifecycle-runtime:2.10.0")
  implementation("androidx.lifecycle:lifecycle-viewmodel:2.10.0")
  implementation("androidx.lifecycle:lifecycle-livedata:2.10.0")
  implementation("androidx.lifecycle:lifecycle-livedata-core:2.10.0")
  implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.10.0")
 }
}
