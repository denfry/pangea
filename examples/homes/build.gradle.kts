description = "Reference plugin: named homes with teleport. One jar for every Pangea platform."

dependencies {
    compileOnly(project(":pangea-api"))
    compileOnly(libs.adventure.api)
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("pangea-plugin.json") {
        expand("version" to version)
    }
}
