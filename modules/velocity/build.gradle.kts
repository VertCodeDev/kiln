// The Velocity plugin: reads the index kiln publish writes and hands every player the Java pack of
// the server they are on. modules/common ships inside it, and so do Gson and SnakeYAML, renamed, so
// they never clash with the proxy's own.
plugins {
    id("kiln.java")
    alias(libs.plugins.shadow)
}

// Velocity 3.4 runs on Java 21 and 4.x on Java 25; built for 21, the plugin runs on both.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    compileOnly(libs.velocity.api)
    implementation(project(":common"))
    implementation(libs.gson)
    implementation(libs.snakeyaml)
    testImplementation(libs.velocity.api)
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("velocity-plugin.json") {
        expand(props)
    }
}

tasks.jar {
    archiveClassifier.set("plain")
}

tasks.shadowJar {
    archiveFileName.set("kiln-velocity.jar")
    archiveClassifier.set("")
    relocate("com.google.gson", "dev.vertcode.kiln.velocity.libs.gson")
    relocate("org.yaml.snakeyaml", "dev.vertcode.kiln.velocity.libs.snakeyaml")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
