pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "iron-millennium"

include(":core:engine", ":core:ui", ":core:ai", ":core:database", ":app")

val localProps = file("local.properties")
val sdkDirFromProps = if (localProps.exists()) {
    java.util.Properties().apply {
        localProps.inputStream().use { load(it) }
    }.getProperty("sdk.dir")
} else null

val hasAndroidSdk = (!sdkDirFromProps.isNullOrBlank() && file(sdkDirFromProps).exists()) ||
    (!System.getenv("ANDROID_HOME").isNullOrBlank() && file(System.getenv("ANDROID_HOME")).exists()) ||
    (!System.getenv("ANDROID_SDK_ROOT").isNullOrBlank() && file(System.getenv("ANDROID_SDK_ROOT")).exists())

if (hasAndroidSdk) {
    include(":android")
}
