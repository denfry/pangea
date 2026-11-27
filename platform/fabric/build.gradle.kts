plugins {
    alias(libs.plugins.fabric.loom)
}

description = "Pangea runtime for Fabric (also expected to run on Quilt Loader). Licensed MIT, see ADR 0002."

dependencies {
    minecraft("com.mojang:minecraft:${libs.versions.minecraft.get()}")
    implementation(libs.fabric.loader)
    implementation(libs.fabric.api)
    // Adventure on Fabric; shipped inside the runtime jar so admins install one file.
    implementation(libs.adventure.platform.fabric)
    include(libs.adventure.platform.fabric)
    implementation(project(":pangea-platform-modded"))
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("fabric.mod.json") {
        expand("version" to version)
    }
}

// API and runtime are plain libraries, not mods: their classes go straight into the runtime jar.
tasks.jar {
    archiveBaseName = "pangea-fabric"
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.startsWith("pangea-") }
            .map { zipTree(it) }
    }) {
        exclude("META-INF/MANIFEST.MF")
    }
}

loom {
    runs {
        named("server") {
            runDir = "../../run/fabric"
        }
    }
}
