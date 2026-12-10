// Lets this pure Kotlin module build on its own (`cd feature/expenses-core && ../../gradlew test`),
// for machines without the Android SDK. The root build ignores this file.
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs {
        create("libs") { from(files("../../gradle/libs.versions.toml")) }
    }
}
rootProject.name = "expenses-core"
