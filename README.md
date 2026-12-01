# AmberCommander

<img src="branding/ambercommander.png" width="128" height="128" alt="AmberCommander">

AmberCommander is a dual-pane file manager for macOS, Windows, and Linux, maintained by **Michal Draminski**. It is based on [muCommander](https://github.com/mucommander/mucommander) and brings in selected features from [trolCommander](https://github.com/trol73/mucommander). AmberCommander has its own releases and development roadmap, with macOS as the primary platform and Windows and Linux support.

[Releases](https://github.com/mdraminski/mucommander/releases) · [Changelog](CHANGELOG.md) · [Issue tracker](https://github.com/mdraminski/mucommander/issues)

## Features

- Browse and manage files in two panels with tabs, bookmarks, and keyboard shortcuts.
- Work with archives and remote locations using the protocols inherited from muCommander.
- Use the integrated terminal and built-in file viewers.
- Run **Show Folders Size** to calculate the sizes of all folders listed in the active panel, without marking them individually. Results appear in the existing Size column.

## Build and run

Use Git and JDK 21 to build AmberCommander 0.1.0 with the Gradle wrapper.

```sh
./gradlew run
./gradlew test
```

On Windows, use `gradlew.bat`. To package the application on the target operating system, use `dmg` on macOS, `msi` on Windows, or `deb`, `rpm`, and `tgz` on Linux. Native installers use the matching Java runtime and platform packaging tools. See the [upstream packaging notes](https://github.com/mucommander/mucommander/wiki/Packaging) for background.

AmberCommander stores settings separately from muCommander. Use `--preferences <folder>` to select an alternate settings directory.

## Contributing

Open issues and pull requests in the [AmberCommander fork](https://github.com/mdraminski/mucommander). Describe what changed and how you verified it. Record user-visible changes under **Unreleased** in the changelog once they are implemented.

## Credits and license

Michal Draminski maintains AmberCommander. Thanks to the muCommander contributors for the foundation and to Oleg Trifonov and the trolCommander contributors for the features adapted from their project. See [LICENSE](LICENSE) for GPL v3 and third-party notices.
