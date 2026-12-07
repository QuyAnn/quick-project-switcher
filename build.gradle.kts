plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.4.0"
    id("org.jetbrains.intellij.platform") version "2.10.2"
}

group = "io.github.quyann.quickprojectswitcher"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    intellijPlatform {
        // Community editions stopped after 2025.3; for 2026.2+ use the unified IntelliJ IDEA artifact.
        intellijIdea("2026.2.5")
    }
}

intellijPlatform {
    pluginConfiguration {
        id = "io.github.quyann.quickprojectswitcher"
        name = "Quick Project Switcher"
        version = project.version.toString()
        description = """
            <p>Quick Project Switcher lets you find and open Favorite and Recent projects by name, path, or git branch from a centered popup.</p>
            <p>Stop hunting through the Recent Projects menu. Open the switcher, type a few characters, and jump straight to the project you want.</p>
            <h3>Features</h3>
            <ul>
              <li>Search Favorite and Recent projects by name, path, or git branch</li>
              <li>Toolbar button next to the project name in the main toolbar</li>
              <li>Keyboard shortcut: Ctrl+Alt+P (Control+Option+P on macOS)</li>
              <li>Centered popup in the current IDE window</li>
              <li>If the project is already open, its existing window is focused instead of opening a duplicate</li>
            </ul>
            <p>Works with IntelliJ IDEA 2026.2 or later, and with other IntelliJ Platform IDEs on the same branch.</p>
        """.trimIndent()
        changeNotes = """
            <h3>1.0.0</h3>
            <p>Initial release.</p>
            <ul>
              <li>Search Favorite and Recent projects by name, path, or git branch</li>
              <li>Toolbar button next to the project name</li>
              <li>Keyboard shortcut: Ctrl+Alt+P</li>
              <li>Centered popup in the current IDE window</li>
              <li>Focuses the existing window if the project is already open</li>
            </ul>
        """.trimIndent()
        ideaVersion {
            sinceBuild = "262"
            // No upper bound: compatible with 2026.2 and later.
            untilBuild = provider { null }
        }
        vendor {
            name = "QuyAnn"
            url = "https://github.com/QuyAnn"
        }
    }

    pluginVerification {
        ides {
            // Latest stable releases of the 2026.2 (sinceBuild) and 2026.3 lines.
            create(org.jetbrains.intellij.platform.gradle.IntelliJPlatformType.IntellijIdea, "2026.2.5")
            create(org.jetbrains.intellij.platform.gradle.IntelliJPlatformType.IntellijIdea, "2026.3.1")
        }
    }
}
