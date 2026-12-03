import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    base
    kotlin("jvm") version "2.4.0" apply false
    kotlin("plugin.serialization") version "2.4.0" apply false
    id("com.google.protobuf") version "0.9.5" apply false
}

subprojects {
    group = "com.frolova"
    version = "2.0.0"
    plugins.withId("org.jetbrains.kotlin.jvm") {
        configure<KotlinJvmProjectExtension> {
            compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
        configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.VERSION_21
            targetCompatibility = JavaVersion.VERSION_21
        }
        dependencies {
            "testImplementation"(kotlin("test"))
            "testImplementation"("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            "testImplementation"("io.mockk:mockk-jvm:1.14.6")
        }
        tasks.withType<Test>().configureEach { useJUnitPlatform(); jvmArgs("-XX:ActiveProcessorCount=2") }
        val ktlint by configurations.creating
        dependencies { ktlint("com.pinterest.ktlint:ktlint-cli:1.7.1:all") }
        val sourceFiles = fileTree(projectDir) {
            include("src/**/*.kt", "*.gradle.kts")
            exclude("build/**")
        }
        val ktlintCheck by tasks.registering(JavaExec::class) {
            group = "verification"
            classpath = ktlint
            mainClass.set("com.pinterest.ktlint.Main")
            args(sourceFiles.files.map { it.absolutePath })
        }
        tasks.register<JavaExec>("ktlintFormat") {
            group = "formatting"
            classpath = ktlint
            mainClass.set("com.pinterest.ktlint.Main")
            args("--format")
            args(sourceFiles.files.map { it.absolutePath })
        }
        tasks.named("check") { dependsOn(ktlintCheck) }
    }
}
val applications = listOf("platform", "contracts", "home-service", "cleaning-service", "history-service")
tasks.named("build") { dependsOn(applications.map { ":$it:build" }) }
tasks.register("test") { dependsOn(applications.map { ":$it:test" }) }
tasks.register("integrationTest") { dependsOn(":integration-tests:test") }
tasks.register("ktlintCheck") { dependsOn(subprojects.map { "${it.path}:ktlintCheck" }) }
tasks.register("ktlintFormat") { dependsOn(subprojects.map { "${it.path}:ktlintFormat" }) }
