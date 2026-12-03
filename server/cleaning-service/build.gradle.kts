plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    application
}
application { mainClass.set("com.frolova.kotlinproject.ApplicationKt") }
dependencies {
    implementation(project(":platform"))
    implementation(project(":contracts"))
    implementation("io.grpc:grpc-netty-shaded:1.76.0")
    implementation("org.apache.kafka:kafka-clients:4.1.1")
    testImplementation("io.ktor:ktor-server-test-host-jvm:3.6.0")
}
