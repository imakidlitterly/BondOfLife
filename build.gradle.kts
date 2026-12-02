plugins {
    java
}

group = "dev.unbound"
version = (findProperty("pluginVersion") as String?) ?: "1.0.0"

base {
    archivesName.set("BondOfLife")
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(21)
}

val packZip by tasks.registering(Zip::class) {
    from("resource-pack")
    archiveFileName.set("BondOfLife-pack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("generated/pack"))
    isReproducibleFileOrder = true
    isPreserveFileTimestamps = false
}

tasks.processResources {
    dependsOn(packZip)
    from(packZip) {
        into("pack")
    }
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}
