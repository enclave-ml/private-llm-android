// The app, and the two libraries it builds from the pinned submodules in libs/.
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}

rootProject.name = "private-llm-android"

include(":app")
include(":pvm")
project(":pvm").projectDir = file("libs/attested-model-delivery/android")
include(":pvc")
project(":pvc").projectDir = file("libs/pvc-android/library")
