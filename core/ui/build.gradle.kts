plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:ai"))
    implementation(project(":core:database"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.json:json:20231013")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("ironmillennium.audio", "off")
}
