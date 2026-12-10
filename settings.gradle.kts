pluginManagement {
    repositories {
        google()
        // Maven Central rate-limits shared CI runner IPs (HTTP 429). Google's
        // GCS mirror of Central has CI-friendly quotas; Central stays as the
        // fallback for anything the mirror does not carry.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central rate-limits shared CI runner IPs (HTTP 429). Google's
        // GCS mirror of Central has CI-friendly quotas; Central stays as the
        // fallback for anything the mirror does not carry.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "Bitstream"

include(":app")
include(":core:model")
include(":core:data")
include(":core:playback")
include(":core:designsystem")
