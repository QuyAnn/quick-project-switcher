plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.4.0"
    id("org.jetbrains.intellij.platform") version "2.10.2"
}

group = "io.github.quyann.quickprojectswitcher"
version = "1.4.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

kotlin {
    jvmToolchain(21)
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
            <h3>1.4.0</h3>
            <ul>
              <li>First public release on JetBrains Marketplace as Quick Project Switcher</li>
              <li>New plugin ID: io.github.quyann.quickprojectswitcher</li>
              <li>Search Favorite and Recent projects by name, path, or git branch</li>
              <li>Toolbar button next to the project name, plus the Ctrl+Alt+P shortcut</li>
              <li>Centered popup in the current IDE window</li>
              <li>Open projects off the EDT so the IDE does not freeze</li>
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
            create(org.jetbrains.intellij.platform.gradle.IntelliJPlatformType.IntellijIdea, "2026.3.0.1")
        }
    }
}
