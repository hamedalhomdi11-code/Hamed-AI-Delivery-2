pluginManagement {
    repositories {
        google()
        // Google-hosted Maven Central mirror avoids transient Maven Central HTTP 429 responses.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Keep a deterministic fallback ahead of the rate-limited canonical endpoint.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}
rootProject.name = "HamedAIDelivery2"
include(":app")
