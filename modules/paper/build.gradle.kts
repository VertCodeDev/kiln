// The Paper plugin: sends the Java pack Kiln published, and puts a menu's marker in front of its
// title for Bedrock players, so the Bedrock pack draws the menu's background. It needs PacketEvents
// on the server; Floodgate is used to tell Bedrock players apart when it is there. modules/common
// ships inside it; Gson comes from Paper. Cloud, which the /kiln commands are built on, ships inside
// it too, moved under dev.vertcode.kiln.libs so it never meets another plugin's copy.
plugins {
    id("kiln.java")
    alias(libs.plugins.shadow)
}

// Servers from 1.21 run Java 21, so the plugin does too.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.packetevents.spigot)
    compileOnly(libs.placeholderapi)
    implementation(project(":common"))
    implementation(libs.cloud.paper)
    // The paged help menu. Adventure comes from Paper, so its copy is left out.
    implementation(libs.cloud.minecraft.extras) {
        exclude(group = "net.kyori")
    }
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
    archiveClassifier.set("plain")
}

tasks.shadowJar {
    archiveFileName.set("kiln-paper.jar")
    archiveClassifier.set("")
    relocate("org.incendo.cloud", "dev.vertcode.kiln.libs.cloud")
    relocate("io.leangen.geantyref", "dev.vertcode.kiln.libs.geantyref")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
