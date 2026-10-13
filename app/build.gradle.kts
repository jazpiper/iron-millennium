plugins {
    kotlin("jvm")
    application
}

application {
    mainClass.set("com.ironmillennium.app.MainKt")
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:database"))
    implementation(project(":core:ai"))
    implementation(project(":core:ui"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("ironmillennium.audio", "off")
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
    workingDir = rootDir
}
