plugins { id("com.android.application") }
android {
 namespace = "ru.nanospora.evabag"
 compileSdk { version = release(37) { minorApiLevel = 1 } }
 defaultConfig {
  applicationId = "ru.nanospora.evabag"
  minSdk = 31
  targetSdk = 34
  versionCode = 9
  versionName = "0.1.0"
 }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
}
dependencies { implementation(fileTree("libs") { include("*.jar") }) }
