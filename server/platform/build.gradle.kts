plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    `java-library`
}
dependencies {
    api("io.ktor:ktor-server-core-jvm:3.6.0")
    api("io.ktor:ktor-server-netty-jvm:3.6.0")
    api("io.ktor:ktor-server-content-negotiation-jvm:3.6.0")
    api("io.ktor:ktor-serialization-kotlinx-json-jvm:3.6.0")
    api("io.ktor:ktor-server-status-pages-jvm:3.6.0")
    api("io.ktor:ktor-server-call-logging-jvm:3.6.0")
    api("io.ktor:ktor-server-swagger-jvm:3.6.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-reactor:1.10.2")
    api("io.r2dbc:r2dbc-pool:1.0.2.RELEASE")
    runtimeOnly("org.postgresql:r2dbc-postgresql:1.0.7.RELEASE")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.37")
}
