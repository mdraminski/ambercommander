# AmberCommander Changelog

## Unreleased

- **Bug reports.** The **AmberCommander version** field in **Report a Bug…** includes the build’s short Git commit SHA when available.

## 0.1.0

The first AmberCommander release for macOS, Windows, and Linux. It builds on muCommander, brings back selected trolCommander features, and introduces its own interface, settings, and release versioning.

### New in AmberCommander

- **Scalable SVG icons.** Choose **AmberFlat** for theme-aware pictograms or **AmberColor** for multicolor illustrations in **Preferences → Appearance**. Both sets cover the interface and file types and scale for Retina and HiDPI displays.
- **AmberCommander identity.** New application artwork and launcher icons, separate settings directories, and a startup screen with the project logo, version, maintainer Michal Draminski, and startup status. **About AmberCommander** opens from the application menu or with **F1** and includes **System**, **README**, **Changelog**, and **Licence**. **System** includes build, Java, OS, locale, and library details with project links.
- **Three themes.** Amber Dark and Amber Light use amber selection bars and contrast-aware marked-file colors. Commander Classic uses blue panels, cyan selection, and yellow marked files. Each theme has its own terminal palette.
- **Look & Feel and dialog refinements.** Amber Dark and Amber Light retain their palettes when switching Look & Feel. Tabs, file panels, and dialog controls have clearer contrast across Look & Feel options. Changing themes preserves the file table’s grid setting.
- **Thumbnails view.** Each pane can show a vertically scrolling grid of adjustable tiles for local files. Image thumbnails support `.jpg`, `.jpeg`, `.png`, `.gif`, `.bmp`, `.wbmp`, `.tif`, `.tiff`, `.psd`, `.psb`, `.webp`, `.wbp`, and `.svg`. On macOS, they also support `.heic` and `.heif`. PDF thumbnails (`.pdf`) show the first page. Items without a readable preview use file icons. Arrow keys move between adjacent tiles, shortened labels preserve extensions where possible, and tooltips show full names. Each pane remembers its view and tile size after restart. Selection, marks, and file actions work in the grid.
- **Folder Properties and permissions.** A single cancellable scan computes the folder’s contents count, total size, and **Size Breakdown** of its largest entries. **Properties** shows the owner and POSIX mode where supported, or the owner, read-only attribute, and expandable access control list on supported Windows filesystems. [muCommander enhancement #1523](https://github.com/mucommander/mucommander/issues/1523) · [PR #1524](https://github.com/mucommander/mucommander/pull/1524)
- **Status bar.** The optional **Disk** meter shows used space and capacity, with used and free space in the tooltip. The optional clock offers **Time** or **Date and Time**, supports 12-hour and 24-hour formats, and hides in narrow windows.
- **Menus and terminal controls.** The new **Tools** menu groups Terminal, Calculator, folder size calculation, and file comparisons. The command bar adds **Terminal**, with optional **F2** alongside **F12**. Each window remembers the terminal’s visibility and height. [muCommander issue #1333](https://github.com/mucommander/mucommander/issues/1333) · [PR #1520](https://github.com/mucommander/mucommander/pull/1520)
- **Filename Sorting.** **Preferences → Folders** shows the active system locale in **System Default**, for example **System Default (en-PL)**, and preserves any saved language choice.
- **Help and updates.** The Help menu points to AmberCommander's project home, English User Guide, and issue tracker. Bug reports include application, OS, and Java versions and offer a field for reviewed logs. The inherited donation and sponsor links are removed. A manual update check explains when the fork has no published releases.

### Adapted from trolCommander

- **Calc folder sizes.** Calculate the sizes of all folders listed in the active pane, including rows outside the viewport, and see the results in the **Size** column. The shortcut is configurable. AmberCommander adds optional theme-aware coloring relative to the largest result, with green below 25%, yellow from 25%, orange from 50%, red from 75%, and dark blue for a confirmed 0 B. The scan queue reuses completed results, avoids duplicate work, and excludes cancelled or unreadable results from the scale. [muCommander PR #1534](https://github.com/mucommander/mucommander/pull/1534)
- **Quick View.** Preview the selected file in the opposite pane. Text is detected by content and includes formats such as `.txt`, `.log`, `.csv`, `.json`, `.xml`, `.yaml`, and `.yml`. Markdown (`.md`, `.markdown`) shows formatted headings, lists, links, and code in the active theme. Image previews support `.jpg`, `.jpeg`, `.png`, `.gif`, `.bmp`, `.wbmp`, `.tif`, `.tiff`, `.psd`, `.psb`, `.webp`, `.wbp`, and `.svg`. On macOS, Quick View also previews `.heic` and `.heif`. PDFs (`.pdf`) include page navigation, a page counter, zoom, and **Fit to Width**. Closing Quick View restores the pane and its tabs.
- **Calculator.** Evaluate decimal, hexadecimal, and binary expressions, including bitwise operators and shifts. Integer results are displayed in all three bases and can be copied individually.
- **JVM memory meter.** An optional meter in the status bar shows used and committed heap, with the heap limit in the tooltip.
- **Background copy progress.** Hiding the copy dialog shows a blue progress meter with the percentage in the status bar. Hover for the current file and total count, or click to reopen the copy dialog.
- **File comparison.** **Compare Files…** opens one file from each pane in a configurable external diff tool. **Compare Matching Files by Content** compares same-named files in the background and marks both files in each differing pair while preserving existing marks.
- **Symbolic link actions.** Create and edit relative or absolute links, or use **Go to Link Target** to open the target folder or highlight the target file. Editing a link preserves its target file. [muCommander enhancement #1480](https://github.com/mucommander/mucommander/issues/1480)

### Fixes for muCommander issues

- **Cancelled copies preserve local destinations.** Cancelling a copy removes the partial output and preserves any existing destination file, including when overwriting or resuming. [muCommander #71](https://github.com/mucommander/mucommander/issues/71)
- **RAR and 7z support in packaged builds.** Restored browsing and extraction. Encrypted RAR entries prompt for a password even when filenames are visible, and extraction failures report an error instead of returning empty files. [muCommander #888](https://github.com/mucommander/mucommander/issues/888)
- **Named pipes no longer block viewing or copying.** **View (F3)** explains that the file is a named pipe. Copying skips pipes and reports how many it skipped. [muCommander #1527](https://github.com/mucommander/mucommander/issues/1527)
- **SMB timeouts leave the file panes responsive.** Disk-space queries run in the background. Packaged builds can load both SMB clients. [muCommander #961](https://github.com/mucommander/mucommander/issues/961)
- **Copied macOS app bundles can be permanently deleted.** Copying symbolic links preserves the link paths without altering permissions or metadata on the targets, including framework directories containing code signatures. [muCommander #857](https://github.com/mucommander/mucommander/issues/857)
- **Nested ZIP archive support.** The reader uses the central directory for ZIP files stored inside other archives, including unencrypted ZIPs written with data descriptors. ZIP read errors and genuine password prompts are handled separately. [muCommander #1146](https://github.com/mucommander/mucommander/issues/1146)
- **Linux TGZ launcher.** Loads bundled Java modules and dependencies, including when the launcher is started through a symbolic link.

#### Related upstream reports checked on macOS

- **Bzip2 module loading.** Listing a folder containing a Bzip2 archive and decompressing it worked in the macOS arm64 package. The build already includes the upstream JPMS change. [muCommander #1528](https://github.com/mucommander/mucommander/issues/1528)
- **RAR folder browsing and moving.** The reported hangs and memory exhaustion did not reproduce when listing a folder with 5,000 RAR files or moving nested folders with RAR archives within and between APFS volumes. [muCommander #912](https://github.com/mucommander/mucommander/issues/912) · [#951](https://github.com/mucommander/mucommander/issues/951)
- **USB folder access.** An ordinary FAT32 USB drive opened successfully. The specific Time Machine case remains unverified. [muCommander #1369](https://github.com/mucommander/mucommander/issues/1369)

## Planned

- Cut and move files through the clipboard.
- Eject volumes from the macOS interface.
- Search file contents as hexadecimal bytes or with a selected text encoding.
- Add a user command menu, histories for viewed and edited files, and additional archive formats.
