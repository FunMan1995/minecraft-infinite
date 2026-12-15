plugins {
    java
}

group = "dev.funman.infinite"
version = "0.1.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.5")
    // Gradle 9 does not put the launcher on the test runtime classpath by itself.
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.14.5")
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    val implVersion = version.toString()
    inputs.property("version", implVersion)
    filesMatching(listOf("paper-plugin.yml", "plugin.yml")) {
        expand("version" to implVersion)
    }
}

tasks.jar {
    archiveBaseName.set("MinecraftInfinite")
    archiveVersion.set(project.version.toString())
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}
