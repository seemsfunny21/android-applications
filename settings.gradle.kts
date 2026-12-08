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

rootProject.name = "SeemsFunnyApplications"

include(":app")
include(":activity-app")
include(":core:shared")
include(":feature:admin")
include(":feature:voltes")
include(":feature:activity")
include(":feature:dromologia")
include(":feature:reminders")
include(":feature:parking")
include(":feature:weather")
include(":feature:tvguide")
include(":feature:predictions")
include(":feature:apothiki")
include(":feature:adeies")
include(":feature:staff")
include(":feature:games")
include(":feature:zelda")
