# AmberCommander User Guide

AmberCommander is a dual-pane file manager for macOS, Windows, and Linux. Each panel can show a different folder or remote location, so you can browse and work across both sides of the window.

## Install

Open [AmberCommander Releases](https://github.com/mdraminski/ambercommander/releases) and choose a package for your operating system and processor.

- **macOS:** Choose Apple Silicon (`arm64` or `aarch64`) or Intel (`x86_64`). If you downloaded a DMG, open it and drag **AmberCommander.app** to **Applications**. If the app came in a ZIP file, extract it first.
- **Windows:** Open the MSI installer, then launch **AmberCommander** from the Start menu. If you chose a ZIP package, extract the entire archive before starting the application.
- **Linux:** Install a DEB or RPM package with your distribution's package manager, or extract the TGZ and run the `ambercommander` launcher from the extracted directory.

AmberCommander stores its preferences separately from muCommander.

## Work with both panels

Open the source folder in one panel and the destination folder in the other. Press **Tab** to switch the active panel. Select the items to work on, then use the command bar or the **File** menu.

| Default key | Action |
| --- | --- |
| **F1** | Open **About AmberCommander** |
| **F2** or **F12** | Toggle **Terminal** |
| **F3** | Open the highlighted file in a viewer |
| **F4** | Open the highlighted file in an editor |
| **F5** | Copy to the other panel's location |
| **F6** | Move to the other panel's location |
| **F7** | Open **New Folder** |
| **F8** | Delete selected items |

Use **Help → Keyboard Shortcuts** to see your active bindings and **Preferences → Shortcuts** to customize them. On macOS, depending on your keyboard settings, you may need to hold **Fn** to send a function key.

## Preview files and check folder sizes

- **View → Quick View** previews the highlighted text file, image, or PDF in the other panel. The PDF controls let you change pages, zoom, and fit the page to the panel width. Select **Quick View** again to restore the file list.
- **Tools → Calc folder sizes** fills the **Size** column for the folders listed in the active panel. Use **Preferences → Folders** to change the optional size colors or the language used for filename sorting. **System Default** shows the locale currently used by the application.
- Open **Properties** on a folder for a **Size Breakdown** of its largest entries. **Properties** also shows permissions where the filesystem supports them.

## Use the terminal and file tools

- **Tools → Terminal** and the **Terminal** button open the integrated terminal. AmberCommander remembers the panel's visibility and height for each window.
- **Tools → Calculator** accepts decimal, hexadecimal, and binary expressions.
- **Tools → Compare Files…** opens the highlighted local file from each panel in an external diff tool. Set the executable and optional arguments under **Preferences → Misc → File Comparison**.
- **Tools → Compare Matching Files by Content** marks files whose names match across the two panels and whose contents differ.
- Use **File → Create Symbolic Link…** or **Edit Symbolic Link…** for local symbolic links, and **Go → Go to Link Target** to open the target location.

## Customize the appearance

Use **View → Themes** or **Preferences → Appearance** to change the theme. **Icon style** offers **AmberFlat** and **AmberColor**. In **Preferences → Appearance → Status Bar**, you can hide the **Disk** and **JVM** meters and choose the clock display and time format.

## Get help

Use **Help → Browse Issues** to look for an existing report or **Help → Report a Bug…** to open the bug report form. Include the steps to reproduce the problem and what you expected to happen. Use **Help → Debug Console** to review relevant logs and remove private information before adding them to the report.

**Help → Check for Updates** checks AmberCommander's GitHub releases. Build details, Java and OS information, the changelog, and the licence are available in **About AmberCommander**.
