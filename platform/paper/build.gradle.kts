description = "Pangea runtime for Paper and Folia. Licensed GPL-3.0 (links paper-api), see ADR 0002."

dependencies {
    compileOnly(libs.paper.api)
    implementation(project(":pangea-runtime"))
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("plugin.yml") {
        expand("version" to version)
    }
}

// The runtime jar carries the API and runtime classes; Paper provides Adventure, Brigadier and Gson.
tasks.jar {
    archiveBaseName = "pangea-paper"
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.startsWith("pangea-") }
            .map { zipTree(it) }
    }) {
        exclude("META-INF/MANIFEST.MF")
    }
}
