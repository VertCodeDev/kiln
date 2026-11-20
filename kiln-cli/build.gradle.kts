// The `kiln` command. The jar carries everything it needs: java -jar kiln.jar build.
plugins {
    id("kiln.java")
    application
}

dependencies {
    implementation(project(":kiln-core"))
    implementation(libs.picocli)
}

application {
    mainClass.set("dev.vertcode.kiln.cli.KilnCommand")
    applicationName = "kiln"
}

tasks.jar {
    archiveFileName.set("kiln.jar")
    manifest {
        attributes("Main-Class" to "dev.vertcode.kiln.cli.KilnCommand", "Implementation-Version" to project.version)
    }
    val runtime = configurations.runtimeClasspath
    dependsOn(runtime)
    from(runtime.map { files -> files.map { file -> if (file.isDirectory) file else zipTree(file) } })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/versions/9/module-info.class", "module-info.class")
}
