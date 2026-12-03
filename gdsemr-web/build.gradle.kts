plugins {
    application
}

dependencies {
    implementation(project(":gdsemr-core"))
    implementation(project(":gdsemr-parser"))
    implementation(project(":gdsemr-storage"))

    implementation("io.javalin:javalin:6.4.0")
    implementation("org.slf4j:slf4j-simple:2.0.16")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.18.2")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.18.2")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.assertj:assertj-core:3.27.3")
}

application {
    mainClass.set("com.gdsemr.dexa.web.DexaWebServer")
}

tasks.register<Jar>("fatJar") {
    archiveBaseName.set("gdsemr-dexa-web")
    archiveClassifier.set("all")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    manifest {
        attributes["Main-Class"] = "com.gdsemr.dexa.web.DexaWebServer"
    }

    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) }
    })
}
