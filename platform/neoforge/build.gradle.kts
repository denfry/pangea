plugins {
    alias(libs.plugins.moddev)
}

description = "Pangea runtime for NeoForge. Licensed MIT, see ADR 0002."

neoForge {
    enable {
        version = libs.versions.neoforge.get()
        isDisableRecompilation = true
    }
}

dependencies {
    implementation(project(":pangea-platform-modded"))
    implementation(libs.adventure.platform.neoforge)
    // Adventure on NeoForge, shipped inside the runtime jar so admins install one file. The
    // artifact already carries Adventure itself through jar-in-jar.
    jarJar(libs.adventure.platform.neoforge) {
        isTransitive = false
        version {
            strictly("[7.2.0,8)")
            prefer(libs.versions.adventure.platform.neoforge.get())
        }
    }
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("META-INF/neoforge.mods.toml") {
        expand("version" to version)
    }
}

// API, runtime and the shared modded code are plain libraries, not mods: their classes go straight
// into the runtime jar, as on Fabric.
tasks.jar {
    archiveBaseName = "pangea-neoforge"
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.startsWith("pangea-") }
            .map { zipTree(it) }
    }) {
        exclude("META-INF/MANIFEST.MF")
    }
}
