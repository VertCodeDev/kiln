// What the server plugins share: reading the index kiln publish writes, finding the pack a server
// wears and keeping the last good copy of each file. No Paper, Velocity or Geyser here, and Gson
// comes from the platform (or, in the Geyser extension, from its own renamed copy).
plugins {
    id("kiln.java")
    `java-library`
}

// The plugins that use it run on Java 21.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    compileOnly(libs.gson)
    testImplementation(libs.gson)
}
