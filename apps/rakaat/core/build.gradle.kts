import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// Counts a recording made on a phone again and prints what happened in it:
//   ./gradlew :core:replay -Pfile=/path/to/recording.rkt
tasks.register<JavaExec>("replay") {
    group = "verification"
    description = "Counts a recording of a prayer again and prints what was read in it."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("app.rakaat.core.TapeKt")
    args((project.findProperty("file") as String?)?.split(",").orEmpty())
}
