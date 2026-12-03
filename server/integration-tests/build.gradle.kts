plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}
dependencies {
    testImplementation(project(":platform"))
    testImplementation(project(":contracts"))
    testImplementation("org.apache.kafka:kafka-clients:4.1.1")
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.1")
}
tasks.test {
    onlyIf {
        gradle.startParameter.taskNames.any { it.substringAfterLast(':') == "integrationTest" || it == ":integration-tests:test" }
    }
    workingDir = rootProject.projectDir
    outputs.upToDateWhen { false }
    testLogging { events("passed", "failed", "skipped") }
}
