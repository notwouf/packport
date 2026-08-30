pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "packport"

include(":adapter-core")
include(":adapter-cli")
include(":adapter-ingest")
include(":adapter-runtime-common")
include(":adapter-fabric")
