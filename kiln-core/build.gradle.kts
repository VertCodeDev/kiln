// The engine: reads kiln.yml, merges the sources, builds both packs, checks them and publishes them
// through a storage provider. No command line here, so a Gradle plugin or a server plugin can use it.
plugins {
    id("kiln.java")
    `java-library`
}

dependencies {
    api(libs.gson)
    implementation(libs.snakeyaml)
}
