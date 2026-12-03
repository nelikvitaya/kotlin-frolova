pluginManagement {
    repositories { gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "kotlinproject"
include("platform", "contracts", "home-service", "cleaning-service", "history-service", "integration-tests")
