pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.neoforged.net/releases") { name = "NeoForged" }
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "pangea"

include("pangea-api", "pangea-runtime", "pangea-platform-paper", "pangea-platform-modded", "pangea-platform-fabric", "pangea-platform-neoforge", "pangea-platform-velocity", "example-homes", "pangea-conformance")
project(":pangea-api").projectDir = file("api")
project(":pangea-runtime").projectDir = file("runtime")
project(":pangea-platform-paper").projectDir = file("platform/paper")
project(":pangea-platform-modded").projectDir = file("platform/modded")
project(":pangea-platform-fabric").projectDir = file("platform/fabric")
project(":pangea-platform-neoforge").projectDir = file("platform/neoforge")
project(":pangea-platform-velocity").projectDir = file("platform/velocity")
project(":example-homes").projectDir = file("examples/homes")
project(":pangea-conformance").projectDir = file("conformance")
