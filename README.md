# AmberCommander

<img src="branding/ambercommander.png" width="128" height="128" alt="AmberCommander">

AmberCommander is a dual-pane file manager for macOS, Windows, and Linux, with development focused on macOS. It builds on [muCommander](https://github.com/mucommander/mucommander), brings back selected [trolCommander](https://github.com/trol73/mucommander) features, and adds tools for previewing, comparing, and organizing files.

[Project Website](https://ambercommander.eu/) · [Website Mirror](https://mdraminski.github.io/ambercommander-mirror/) · [Source on GitHub](https://github.com/mdraminski/ambercommander) · [Releases](https://github.com/mdraminski/ambercommander/releases) · [User Guide](docs/USER_GUIDE.md) · [Changelog](CHANGELOG.md) · [Issue tracker](https://github.com/mdraminski/ambercommander/issues)

## Project Origins

I used muCommander and trolCommander on several computers over many years. I’m grateful to the authors and both communities for building, improving, and supporting the tools I relied on. When trolCommander development largely stopped and the features I was waiting for in muCommander took time to arrive, I saw an opportunity to build on both projects.

I’m a longtime Java developer from Poland. I started my own muCommander fork to bring back features I missed and build tools that make my daily work easier. Modern AI tools help me develop and maintain the fork quickly and independently. I’m building AmberCommander for my own daily use and sharing it with anyone who enjoys the same way of working.

The name **AmberCommander** comes from Baltic amber, often called *the gold of the north*. It’s a nod to Poland’s Baltic coast and to the country I’m proud to call home.

## Features

- **Dual-pane file management.** Work with tabs, bookmarks, archives, and remote locations from the same window.
- **Quick View and Thumbnails view.** Preview text, formatted Markdown, images, and PDFs in the other panel, or browse local image and PDF thumbnails in a resizable grid.
- **Disk Usage Analyzer.** Explore what takes up space inside a folder with an interactive sunburst chart. Drill into subfolders and switch between file size and size on disk.
- **Folder sizes and properties.** Fill the **Size** column with **Calc folder sizes**, or open **Properties** for a **Size Breakdown** and available permission details.
- **File tools.** Compare files by content or in an external diff tool, open the integrated terminal, manage symbolic links, and follow background copy progress from the status bar.
- **Themes and icons.** Choose Amber Dark, Amber Light, or Commander Classic, and switch between the scalable **AmberFlat** and **AmberColor** icon sets.

## Screenshots

![AmberCommander on macOS with Disk Usage Analyzer in front of Quick View and the Thumbnails view with a saved image filter](docs/images/ambercommander-showcase.png)

[Disk Usage Analyzer](docs/assets/screenshots/disk-usage-analyzer.png) · [Quick View](docs/images/ambercommander-quick-view-amberflat.png) · [Thumbnails with a saved filter](docs/images/ambercommander-thumbnails-saved-filter.png)

## Installation

Download the package for your operating system and processor architecture from the [latest AmberCommander release](https://github.com/mdraminski/ambercommander/releases/latest).

The macOS DMG, Windows MSI and ARM64 ZIP, and Linux DEB and RPM packages include Java 21.

- **macOS.** Open the disk image and drag AmberCommander to **Applications**. If you have a ZIP package, extract it first.
- **Windows.** Run the MSI installer and open AmberCommander from the Start menu.
- **Linux.** Install a DEB or RPM package with your package manager. The TGZ requires a separate Java 21 runtime. After extracting it, run the `ambercommander` launcher.

AmberCommander stores settings separately from muCommander. See the [User Guide](docs/USER_GUIDE.md) for installation details and keyboard shortcuts.

## Build from source

Use Git and JDK 21. From a checkout of this repository, use the Gradle wrapper to run the application and its tests.

```sh
./gradlew run
./gradlew test
```

On Windows, building the native Share component requires Visual Studio Build Tools with the C++20 desktop workload and Windows SDK for the target architecture. Use `gradlew.bat run` and `gradlew.bat test`. To start with a separate preferences directory, pass `--preferences <folder>` to AmberCommander.

### Package the application

Build on the target operating system. Run `git submodule update --init jre` to fetch the pinned runtime images, or pass `-PruntimeImage=/path/to/runtime` to use an existing image for the target system and architecture.

- **macOS.** Use `macAppImage` for `build/AmberCommander.app` or `dmg` for a disk image. For example, `./gradlew macAppImage -Parch=aarch64 -PskipDmgSign` builds an Apple Silicon app for local testing.
- **Windows.** Use `gradlew.bat msi`.
- **Linux.** Use the `deb`, `rpm`, or `tgz` task for the package you need.

See the [upstream packaging notes](https://github.com/mucommander/mucommander/wiki/Packaging) for platform tooling and background.

## Contributing

- **Report a bug or suggest a feature.** For a bug report, include the AmberCommander version, operating system, steps to reproduce, and what you expected to happen. For a feature request, describe the workflow you want to improve. [Issue tracker](https://github.com/mdraminski/ambercommander/issues)
- **Open a pull request.** Describe the change and how you verified it. Record user-visible changes under **Unreleased** in the [changelog](CHANGELOG.md). [AmberCommander pull requests](https://github.com/mdraminski/ambercommander/pulls)

## Credits and license

**Michal Draminski** maintains AmberCommander. Thanks to the muCommander contributors for the foundation and to Oleg Trifonov and the trolCommander contributors for the features adapted from their project.

Copyright © 2026 Michal Draminski for original AmberCommander contributions. AmberCommander is distributed under the [GNU GPL v3 or later](LICENSE). Original author credits and third-party licenses are preserved.
