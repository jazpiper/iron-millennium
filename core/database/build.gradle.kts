plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":core:engine"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.json:json:20231013")
    implementation("org.xerial:sqlite-jdbc:3.45.1.0")
    compileOnly("androidx.room:room-common:2.6.1")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
}

tasks.test {
    useJUnitPlatform()
}
