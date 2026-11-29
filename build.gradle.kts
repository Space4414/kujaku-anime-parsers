plugins {
    kotlin("jvm") version "2.2.21"
    `maven-publish`
}

group = "com.github.Space4414"
version = "0.1.0-SNAPSHOT"

kotlin { jvmToolchain(17) }

repositories { mavenCentral() }

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.json:json:20250517")
    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
}

tasks.test { useJUnitPlatform() }

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifactId = "kujaku-anime-parsers"
        }
    }
}
