// The Geyser extension: reads the index kiln publish writes, downloads the Bedrock packs it is told
// to load and hands them to Geyser, so nobody copies a pack into Geyser by hand. Gson and SnakeYAML
// ship inside it, renamed, so they never clash with Geyser's own.
plugins {
    id("kiln.java")
    alias(libs.plugins.shadow)
}

// Geyser runs on Java 21 and later, so the extension does too.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    compileOnly(libs.geyser.api)
    implementation(project(":common"))
    implementation(libs.gson)
    implementation(libs.snakeyaml)
    testImplementation(libs.geyser.api)
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("extension.yml") {
        expand(props)
    }
}

tasks.jar {
    archiveClassifier.set("plain")
}

tasks.shadowJar {
    archiveFileName.set("kiln-geyser.jar")
    archiveClassifier.set("")
    relocate("com.google.gson", "dev.vertcode.kiln.geyser.libs.gson")
    relocate("org.yaml.snakeyaml", "dev.vertcode.kiln.geyser.libs.snakeyaml")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
