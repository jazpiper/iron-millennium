plugins {
    kotlin("jvm") version "1.9.22" apply false
    kotlin("android") version "1.9.22" apply false
    id("com.android.application") version "8.10.0" apply false
}

allprojects {
    repositories {
        mavenCentral()
        google()
    }
}
