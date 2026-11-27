plugins {
    `java-library`
    alias(libs.plugins.moddev)
}

description = "Code shared by the Pangea runtimes for mod loaders (Fabric, NeoForge). Vanilla classes only. Licensed MIT."

neoForge {
    // Vanilla mode: plain Minecraft classes, no loader. Both loaders run Mojang names since 26.1.
    enable {
        neoFormVersion = libs.versions.neoform.get()
        isDisableRecompilation = true
    }
}

dependencies {
    api(project(":pangea-runtime"))
    // Provided at runtime by adventure-platform-fabric / adventure-platform-neoforge.
    compileOnly(libs.adventure.api)
}
