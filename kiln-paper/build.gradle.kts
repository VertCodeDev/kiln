// The Paper plugin: puts a menu's marker in front of its title for Bedrock players, so the
// Bedrock pack draws the menu's background. Java players see nothing change. It needs PacketEvents
// on the server; Floodgate is used to tell Bedrock players apart when it is there.
plugins {
    id("kiln.java")
}

// Servers from 1.21 run Java 21, so the plugin does too.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.packetevents.spigot)
    testImplementation(libs.paper.api)
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.jar {
    archiveFileName.set("kiln-paper.jar")
}
