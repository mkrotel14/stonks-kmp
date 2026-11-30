pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // LiveKit's audioswitch transitive dependency is only published on JitPack.
        maven("https://jitpack.io")
    }
}

rootProject.name = "stonks-kmp"

include(":shared")
include(":androidApp")
