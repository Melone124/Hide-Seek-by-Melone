plugins {
    java
}

group = "de.melone.hideandseak"

// Versions-Archiv-Pattern: vor jedem Release hochstufen.
// Start bei 0.1.0 (Neuentwicklung) -> 2.0.0 sobald das Phase-4b-Gate besteht.
version = "0.1.0"

// 1.21.x laeuft auf Java 21.
java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Server-API fuer MC 1.21.10 (zur Laufzeit von Paper bereitgestellt).
    // Bewusst gegen die Zielserver-Version gebaut -> laeuft auch auf neueren 1.21.x.
    compileOnly("io.papermc.paper:paper-api:1.21.10-R0.1-SNAPSHOT")
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveBaseName.set("HideAndSeak")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())
}

// Legt das fertige JAR versioniert im Archiv ab (ueberschreibt nie einen alten Release).
val copyPluginJar by tasks.register<Copy>("copyPluginJar") {
    dependsOn(tasks.jar)
    from(tasks.jar)
    into(layout.projectDirectory.dir("versions"))
}

tasks.build {
    dependsOn(copyPluginJar)
}

tasks.withType<JavaCompile> {
    options.compilerArgs.add("-Xlint:deprecation")
}
