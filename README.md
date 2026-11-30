# Quick Project Switcher

Quick Project Switcher is an IntelliJ Platform plugin that finds and opens Favorite and Recent projects by name, path, or git branch.

Source: [QuyAnn/quick-project-switcher](https://github.com/QuyAnn/quick-project-switcher)

## Features

- Search Favorite and Recent projects by name, path, or git branch
- Toolbar button next to the project name in the main toolbar
- Keyboard shortcut: **Ctrl+Alt+P** (Control+Option+P on macOS)
- Centered popup in the current IDE window
- If the project is already open, its existing window is focused instead of opening a duplicate

## Requirements

IntelliJ IDEA 2026.2 or later (build 262+). The plugin depends only on the IntelliJ Platform, so other IDEs on the same branch (PyCharm, WebStorm, GoLand, and similar) are supported as well.

## Install

Once the plugin is approved on [JetBrains Marketplace](https://plugins.jetbrains.com/), open **Settings | Plugins | Marketplace**, search for **Quick Project Switcher**, and click **Install**.

You can also install a local build from disk: **Settings | Plugins | gear icon | Install Plugin from Disk...**, then choose `build/distributions/quick-project-switcher-1.4.0.zip`.

## Usage

1. Press **Ctrl+Alt+P**, use **File | Search Projects**, or click the toolbar button next to the project name.
2. Type to filter projects by name, path, or git branch.
3. Use Up/Down and Enter to open a project. An already-open project brings its window to the front.

## Build

You need JDK 21 or later.

```bash
./gradlew buildPlugin
```

The distribution zip is written to `build/distributions/quick-project-switcher-1.4.0.zip`.

To check binary compatibility with recent IntelliJ IDEA releases:

```bash
./gradlew verifyPlugin
```

## License

[MIT](LICENSE) © 2026 QuyAnn
