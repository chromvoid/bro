pluginManagement {
    val jvmOnly = providers.gradleProperty("mobileJvmOnly").map(String::toBoolean).orElse(false).get()
    repositories {
        if (jvmOnly) mavenCentral()
        google {
            // Resolve Central artifacts there first. The Linux runner needs a mirror for Google Maven.
            if (jvmOnly) {
                url = uri("https://maven.aliyun.com/repository/google")
            }
            content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("androidx.*"); includeGroupByRegex("com\\.google.*") }
        }
        if (!jvmOnly) mavenCentral()
        gradlePluginPortal()
    }
}
val jvmOnly = providers.gradleProperty("mobileJvmOnly").map(String::toBoolean).orElse(false).get()
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 1.78.0's official AARs are released before Maven Central publication.
        // Restrict this artifact-only repository to the three pinned Filament modules.
        exclusiveContent {
            forRepository {
                ivy {
                    name = "FilamentRelease"
                    url = uri("https://github.com/google/filament/releases/download")
                    patternLayout { artifact("v[revision]/[artifact]-v[revision]-android.[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter {
                includeModule("com.google.android.filament", "filament-android")
                includeModule("com.google.android.filament", "gltfio-android")
                includeModule("com.google.android.filament", "filament-utils-android")
            }
        }
        if (jvmOnly) mavenCentral()
        google {
            if (jvmOnly) {
                url = uri("https://maven.aliyun.com/repository/google")
            }
            content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("androidx.*"); includeGroupByRegex("com\\.google.*") }
        }
        if (!jvmOnly) mavenCentral()
    }
}
rootProject.name = "AssistantMobile"
include(":core", ":plugin-api", ":plugin-trading")
project(":plugin-trading").projectDir = file("../plugins/trading/mobile")
// The Linux lane exercises the same common/JVM sources without an Android SDK.
if (!jvmOnly) {
    include(":design", ":sharedUi")
    if (providers.gradleProperty("mobileIosOnly").map(String::toBoolean).getOrElse(false)) {
        project(":design").buildFileName = "ios.gradle.kts"
    } else {
        include(":androidPlatform", ":androidApp")
    }
}
