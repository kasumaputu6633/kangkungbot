plugins {
    java
    application
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = "dev.kasuma"
version = "1.0.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

application {
    mainClass = "dev.kasuma.bot.Main"
}

repositories {
    mavenCentral()
    maven("https://maven.lavalink.dev/releases")
    maven("https://jitpack.io")
}

dependencies {
    implementation("net.dv8tion:JDA:6.4.1")
    implementation("ch.qos.logback:logback-classic:1.5.18")
    implementation("io.github.cdimascio:dotenv-java:3.2.0")
    implementation("com.google.code.findbugs:jsr305:3.0.2")

    // Lavalink client
    implementation("dev.arbjerg:lavalink-client:3.4.0")

    // Spotify Web API
    implementation("se.michaelthelin.spotify:spotify-web-api-java:9.2.0")

    // OkHttp (used by Spotify client)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Jackson (JSON)
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")

    // SQLite
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
}

tasks.shadowJar {
    archiveClassifier = ""
    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
