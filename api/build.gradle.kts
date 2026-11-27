plugins {
    `java-library`
}

description = "Pangea plugin API: the only platform surface a Pangea plugin compiles against."

dependencies {
    // Provided at runtime by the platform (Paper, Velocity) or by adventure-platform-mod (Fabric, NeoForge).
    compileOnlyApi(libs.adventure.api)
}

java {
    withSourcesJar()
    withJavadocJar()
}

tasks.javadoc {
    // Record components and type parameters are documented in prose; keep every other doclint check.
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:all,-missing", "-quiet")
}
