
plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    `java-library`
    id("com.google.protobuf")
}
dependencies {
    api("io.grpc:grpc-protobuf:1.76.0")
    api("io.grpc:grpc-stub:1.76.0")
    api("io.grpc:grpc-kotlin-stub:1.5.0")
    api("com.google.protobuf:protobuf-java:4.33.0")
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    compileOnly("javax.annotation:javax.annotation-api:1.3.2")
}
protobuf {
    protoc { artifact = "com.google.protobuf:protoc:4.33.0" }
    plugins {
        create("grpc") { artifact = "io.grpc:protoc-gen-grpc-java:1.76.0" }
        create("grpckt") { artifact = "io.grpc:protoc-gen-grpc-kotlin:1.5.0:jdk8@jar" }
    }
    generateProtoTasks {
        all().forEach { task ->
            task.plugins {
                create("grpc")
                create("grpckt")
            }
        }
    }
}
