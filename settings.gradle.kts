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
    }
}

rootProject.name = "free-this-app"

// Pure Kotlin logic shared by every screen. Builds and tests without the Android SDK.
include(":feature:expenses-core")

// Pass -PjvmOnly to build only the pure Kotlin modules (useful where no Android SDK is installed).
if (!providers.gradleProperty("jvmOnly").isPresent) {
    include(":app")
    include(":core:designsystem")
    include(":core:feature-api")
    include(":feature:expenses")
}
