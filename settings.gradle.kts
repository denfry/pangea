pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "pangea"

include("pangea-api", "pangea-runtime", "pangea-platform-paper", "pangea-platform-fabric", "example-homes", "pangea-conformance")
project(":pangea-api").projectDir = file("api")
project(":pangea-runtime").projectDir = file("runtime")
project(":pangea-platform-paper").projectDir = file("platform/paper")
project(":pangea-platform-fabric").projectDir = file("platform/fabric")
project(":example-homes").projectDir = file("examples/homes")
project(":pangea-conformance").projectDir = file("conformance")
