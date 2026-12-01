# Changelog

User-visible changes to AmberCommander are recorded here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and AmberCommander uses its own [Semantic Versioning](https://semver.org/).

## [Unreleased]

Add an entry here when a user-visible change lands.

## 0.1.0

### Added

- **Show Folders Size** calculates sizes for all folders listed in the active pane, including rows outside the visible viewport. It uses the existing background worker and displays results in the Size column. The action appears in the View menu and can be assigned a keyboard shortcut. Adapted from trolCommander in [muCommander PR #1534](https://github.com/mucommander/mucommander/pull/1534).
- AmberCommander application artwork and launcher icons for macOS, Windows, and Linux.
- A new startup screen with the AmberCommander logo, build version, author Michal Draminski, and startup status. The first-run and About dialogs also use the fork's branding.

### Changed

- AmberCommander starts its own release numbering at 0.1.0.
- The fork uses its own application identity and settings directories. Update checks and project links point to the AmberCommander fork.
- Folder-size jobs reuse cached file attributes when queued, avoiding redundant filesystem access on the UI thread.

## Planned

These items are on the roadmap. Move them to **Unreleased** as they are implemented.

- Directory-size colors relative to the largest completed scan in the panel. Use red at 75–100%, orange at 50–<75%, yellow at 25–<50%, green below 25% for positive sizes, and blue for confirmed zero-byte folders. Keep normal theme text for incomplete results, adapt the colors to the cell background, and use the same scale for one or two directories.
- A visible terminal button and an optional F2 shortcut.
- A programmer's calculator with decimal, hexadecimal, and binary modes.
- Updated action icons, main window, preferences, and dialogs.
- File preview in the opposite pane.
- Create, edit, and follow symbolic links.
- Compare two files in a diff tool and compare file contents across panes.
- Cut and move files through the clipboard.
- Eject volumes from the macOS interface.
- Search file contents as hexadecimal bytes or with a selected text encoding.
- User command menu, histories for viewed and edited files, and additional archive formats.
- Optional JVM heap indicator.
- A visual folder-size analyzer as a separate view for a selected folder, based on [muCommander PR #1524](https://github.com/mucommander/mucommander/pull/1524).

[Unreleased]: https://github.com/mdraminski/mucommander/commits/ambercommander/initial-release
