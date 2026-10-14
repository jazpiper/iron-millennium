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
    useJUnitPlatform { excludeTags("balance") }
    systemProperty("ironmillennium.audio", "off")
}

// Python mirror of the 120-turn archetype checks; part of the balance harness, kept out of `test` so `test` needs no python3.
val balanceOracle = tasks.register<Exec>("balanceOracle") {
    group = "verification"
    description = "Runs scripts/verify_game_balance.py (python3) and fails on a non-zero exit."
    workingDir = rootDir
    commandLine("python3", "scripts/verify_game_balance.py")
}

// Balance measurement (BALANCE_PLAN B0): ./gradlew :app:balanceReport [-Pbalance.nations=KOR,USA -Pbalance.seeds=1,7 -Pbalance.from=1 -Pbalance.to=120 -Pbalance.mode=auto|worstStability|spammer|abuse -Pbalance.difficulty=easy|normal|hard]
tasks.register<Test>("balanceReport") {
    group = "verification"
    description = "Runs the Python oracle, the long multi-nation @Tag(\"balance\") checks and the headless balance harness; writes the summary and per-run CSVs to app/build/balance."
    dependsOn(balanceOracle)
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("balance") }
    systemProperty("ironmillennium.audio", "off")
    systemProperty("balance.outDir", layout.buildDirectory.dir("balance").get().asFile.absolutePath)
    listOf("nations", "seeds", "from", "to", "mode", "difficulty").forEach { key ->
        findProperty("balance.$key")?.let { systemProperty("balance.$key", it.toString()) }
    }
    outputs.upToDateWhen { false }
    testLogging.showStandardStreams = true
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
    workingDir = rootDir
}
