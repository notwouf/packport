plugins {
    id("application")
}

dependencies {
    implementation(project(":adapter-core"))
    implementation(project(":adapter-ingest"))

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

application {
    mainClass.set("com.packport.cli.PackportCli")
}
