pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "ANDROGENT"

include(
    ":app",
    ":ai-engine:tool-registry",
    ":ai-engine:inference",
    ":ai-engine:model-manager",
    ":ai-engine:agent-core",
    ":android-integration:application-manager",
    ":android-integration:communication",
    ":android-integration:media",
    ":android-integration:files",
    ":android-integration:system-tools",
    ":android-integration:widgets",
    ":speech:asr",
    ":speech:tts",
    ":speech:wake-word",
    ":integrations:adapters",
    ":3d-engine",
    ":local-memory"
)
