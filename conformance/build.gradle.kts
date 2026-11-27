description = "Conformance harness: drives a real server with a vanilla-protocol bot and checks plugin behaviour."

// Plain JDK on purpose: the harness must not share code with what it tests.
dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.jar {
    archiveFileName = "pangea-conformance.jar"
    manifest {
        attributes("Main-Class" to "io.github.denfry.pangea.conformance.Conformance")
    }
}
