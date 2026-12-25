plugins { id("com.android.application") }
android {
 namespace = "ru.nanospora.evabag"
 buildToolsVersion = "37.0.0"
 compileSdk { version = release(37) { minorApiLevel = 1 } }
 defaultConfig {
  applicationId = "ru.nanospora.evabag"
  minSdk = 31
  targetSdk = 34
  versionCode = 25
  versionName = "1.0.15"
 }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
}
dependencies { implementation(fileTree("libs") { include("*.jar") }) }
