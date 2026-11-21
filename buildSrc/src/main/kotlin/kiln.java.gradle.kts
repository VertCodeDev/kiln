// Every module: Java 25, UTF-8, JSpecify for nullness (@NullMarked on every type), JUnit 5.
plugins {
    java
}

val libs = the<VersionCatalogsExtension>().named("libs")

group = rootProject.group
version = rootProject.version

// modules/core builds kiln-core-<version>.jar, as it did before the modules moved.
base {
    archivesName.set("kiln-${project.name}")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(libs.findVersion("java").get().requiredVersion))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.findVersion("java").get().requiredVersion.toInt())
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

dependencies {
    compileOnly(libs.findLibrary("jspecify").get())
    testCompileOnly(libs.findLibrary("jspecify").get())
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}
