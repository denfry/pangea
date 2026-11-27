description = "Pangea runtime for Velocity. Licensed MIT, see ADR 0002."

dependencies {
    // Velocity provides its API, Adventure, Brigadier, Gson and SLF4J at runtime.
    compileOnly(libs.velocity.api)
    implementation(project(":pangea-runtime"))
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("velocity-plugin.json") {
        expand("version" to version)
    }
}

// API and runtime classes go straight into the plugin jar, as on the other platforms.
tasks.jar {
    archiveBaseName = "pangea-velocity"
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.startsWith("pangea-") }
            .map { zipTree(it) }
    }) {
        exclude("META-INF/MANIFEST.MF")
    }
}
