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
    useJUnitPlatform { excludeTags("balance") }
    systemProperty("ironmillennium.audio", "off")
}

// Long full-campaign grade-band checks kept out of `test`: ./gradlew :core:ui:balanceTest
tasks.register<Test>("balanceTest") {
    group = "verification"
    description = "Runs the core/ui tests tagged \"balance\" (full 120-turn campaigns per nation)."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("balance") }
    systemProperty("ironmillennium.audio", "off")
}
