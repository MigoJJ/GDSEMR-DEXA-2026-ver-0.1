plugins {
    application
}

dependencies {
    implementation(project(":gdsemr-core"))
    implementation(project(":gdsemr-storage"))
    implementation(project(":gdsemr-parser"))
    
    // OpenJFX from /usr/share/openjfx/lib
    compileOnly(fileTree("/usr/share/openjfx/lib") { include("*.jar") })
    testImplementation(fileTree("/usr/share/openjfx/lib") { include("*.jar") })

    // OpenJFX Maven dependencies for runtime execution convenience if needed
    val javafxVersion = "21.0.5"
    listOf("base", "controls", "fxml", "graphics").forEach { module ->
        implementation("org.openjfx:javafx-$module:$javafxVersion:linux")
    }

    implementation("org.slf4j:slf4j-simple:2.0.16")
}

application {
    mainClass.set("com.gdsemr.dexa.app.DexaLauncher")
    applicationDefaultJvmArgs = listOf(
        "--module-path", "/usr/share/openjfx/lib",
        "--add-modules", "javafx.controls,javafx.fxml"
    )
}
