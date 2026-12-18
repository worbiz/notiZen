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

rootProject.name = "notiZen"

include(
    ":composeApp",
    ":androidApp",
    ":desktopApp",
    ":core:model",
    ":core:common",
    ":core:data",
    ":core:crypto",
    ":core:archive",
    ":core:export",
    ":core:platform",
)
