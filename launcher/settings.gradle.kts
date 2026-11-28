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
rootProject.name = "Launcher"

include(":app")
include(":core:model", ":core:data", ":core:ui")
include(":feature:home", ":feature:drawer", ":feature:settings", ":feature:widgets")
