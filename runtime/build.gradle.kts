plugins {
    `java-library`
}

description = "Platform-neutral Pangea runtime: plugin loading, events, commands, data encoding."

dependencies {
    api(project(":pangea-api"))
    // All three ship with Minecraft 26.3 and every v1 platform; never bundled.
    compileOnly(libs.adventure.api)
    compileOnly(libs.brigadier)
    compileOnly(libs.gson)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.adventure.api)
    testImplementation(libs.adventure.text.serializer.plain)
    testImplementation(libs.brigadier)
    testImplementation(libs.gson)
}
