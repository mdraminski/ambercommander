# AmberCommander User Guide

AmberCommander is a dual-pane file manager for macOS, Windows, and Linux. Each panel can show a different folder or remote location, so you can browse and work across both sides of the window.

## Contents

- [Install](#install)
- [Work with both panels](#work-with-both-panels)
- [Quick Search and Filter Files](#quick-search-and-filter-files)
- [Tabs and bookmarks](#tabs-and-bookmarks)
- [File operations and background tasks](#file-operations-and-background-tasks)
- [Preview files and check folder sizes](#preview-files-and-check-folder-sizes)
- [Thumbnails view](#thumbnails-view)
- [Use the terminal and file tools](#use-the-terminal-and-file-tools)
- [Customize the appearance](#customize-the-appearance)
- [Status bar and external drives](#status-bar-and-external-drives)
- [Get help](#get-help)

## Install

Choose the package for your operating system and processor on the [AmberCommander Releases](https://github.com/mdraminski/ambercommander/releases) page.

The macOS DMG, Windows MSI and ARM64 ZIP, and Linux DEB and RPM packages include Java 21.

- **macOS:** Choose the **DMG** for Apple Silicon (`aarch64`, also called `arm64`) or Intel (`x86_64`). Open the DMG, drag **AmberCommander.app** to **Applications**, and launch it from there.
- **Windows x86_64:** Run the **MSI** installer and start AmberCommander from the Start menu.
- **Windows ARM64:** Extract the entire **ZIP** to a folder, then run **AmberCommander.exe** from that folder.
- **Linux:** Install the **DEB** or **RPM** for your distribution and processor. The **TGZ** requires a separate Java 21 runtime. After extracting it, run the `ambercommander` launcher. It uses Java from `JAVA_HOME` when set and available, or from `PATH` otherwise.

AmberCommander stores its preferences separately from muCommander.

## Work with both panels

Open the source folder in one panel and the destination folder in the other. Press **Tab** to switch the active panel. Select the items to work on, then use the command bar or the **File** menu.

To work on several items, highlight each one and use **Mark → Mark/unmark**. The status bar shows how many items you marked. File operations use the marked items when there are any. When you press **F5** or **F6**, review the destination shown in the dialog before confirming.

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

Use **Help → Keyboard Shortcuts** to see your active bindings and **Preferences → Shortcuts** to customize them. On macOS, depending on your keyboard settings, you may need to hold **Fn** to send a function key. The command bar also includes **Refresh (F9)** and **Close (F10)**.

### Quick Search and Filter Files

With the file list or thumbnail grid focused, type part of a file or folder name. Quick Search ignores case and hides non-matching items in the active panel by default. Use **↑** and **↓** to move between matches. **Backspace** broadens the search. Press **Esc** or wait for the timeout to restore the previous listing.

In **Preferences → Folders → Quick search**, choose **Hide non-matching items** or **Dim non-matching items**. Dim keeps items in place and fades unmatched names and thumbnails. The default timeout is two seconds. Set it to zero to disable automatic clearing.

Use **View → Filter Files…** for a longer-lasting filter. For example, enter `*.jpg, *.heic` and return focus to the panel. Type `sun` to find matching photos and folders. Quick Search only searches the current panel’s filtered results. Pressing **Esc** during Quick Search leaves the file filter in place.

## Tabs and bookmarks

- Use **File → New tab** to open your home folder in a new tab in the active panel. To open a highlighted folder in a new tab, use **File → Open in new tab**. Click a tab to switch to it and use its close button to dismiss it.
- To save the current folder, choose **Bookmarks → Add bookmark**, give the location a name, and click **Add**. Open it again from **Bookmarks** or from the drive selector next to the path bar.
- To remove a saved location, open **Bookmarks → Edit bookmarks**, select the entry and click **Remove**. Close the dialog when you finish. Removing the bookmark leaves the folder and its files on disk.

### File operations and background tasks

Copying, moving, and other long file operations show a progress window. Use **Hide** to dismiss the progress window while the operation continues. A blue meter on the status bar reports progress for the whole task.

- Click a meter to reopen its progress window.
- When the meters run out of room, use **Background tasks (N)** to find and reopen a hidden operation.
- To stop a hidden operation, reopen its progress window and use **Stop**. Before confirming deletion, review the selected items and check whether they will go to the Trash or be deleted permanently.

## Preview files and check folder sizes

### Quick View

Press **F3** for a separate viewer. To preview a file while browsing, highlight it and turn on **View → Quick View**. The other panel displays the highlighted file and updates as you move through the list. Choose **Quick View** again to restore the other panel.

Quick View displays text files such as `.txt`, `.log`, `.csv`, `.json`, `.xml`, `.yaml`, and `.yml`. Markdown files (`.md`, `.markdown`) display formatted headings, lists, and code. PDF previews include **Previous**, **Next**, **Zoom In**, **Zoom Out**, and **Fit to Width**.

### Thumbnails view

1. Make the panel you want to change active and select **View → Thumbnails view**.
2. Use **Thumbnail Size** to change how many tiles fit across the panel. The arrow keys move between adjacent tiles.
3. Use file commands on the tiles just as you would in the file list. Hover over a shortened name to see the full filename.

The app generates thumbnails for local images and the first page of local PDFs. Files that cannot be previewed, including unreadable images, use their file icon. Each panel remembers its view and tile size after restart.

Both views support common image formats including JPEG, PNG, GIF, BMP, WBMP, TIFF, PSD, PSB, WebP, and SVG. On macOS they also support HEIC and HEIF.

### Folder sizes and properties

- **Tools → Calc folder sizes** fills the **Size** column for folders in the active panel. Each panel has a separate blue status bar showing completed folders out of the total. Click it (or its entry under **Background tasks**) and choose **Stop** to keep completed sizes and discard the unfinished scan. Run the command again to calculate the remaining sizes. Configure the optional size colors under **Preferences → Folders**. That tab also includes **Filename Sorting**, where **System Default** shows the locale used for sorting.
- **Tools → Disk Usage Analyzer** scans the current local folder. To scan a specific folder, right-click it in the list or Thumbnails view and choose **Disk Usage Analyzer…** below **Properties**, or use the button in folder Properties.
  - Hover over **Scanning…** for the current folder. The counters show files and folders visited so far. **Stop** cancels the scan. An orange dot flags a partial result or unavailable allocation data.
  - **Size on disk** (default) reports blocks allocated to regular files. **File size** reports logical lengths. Switch modes without rescanning. The chart, percentages and sorted list follow the selected mode. Both sizes appear in the details. The app remembers your choice. If allocation information is unavailable, the analyzer shows file sizes and a warning.
  - Each ring represents another level. Click a folder segment or double-click a folder in the list to explore it. Click the center to go up. Use the mouse Back and Forward buttons to revisit folders within the analyzer. Larger segments show names and sizes.
  - Click a folder name in the path bar to visit it. Click the arrow beside it to choose a subfolder. Scanned subfolders appear largest first in the selected size mode. Outside the scan, the menu lists names alphabetically. Choosing a location outside the current scan starts a new scan. Click **…** for hidden ancestors.
  - Click the disk icon or empty space in the path bar to enter an absolute or relative folder path. Press **Enter** to navigate or **Esc** to cancel.
  - Hover over a segment to highlight its branch and see its size and percentage of the folder at the center. Folder cards show file and folder counts and up to five of the largest direct subfolders. The bars show their shares of the hovered folder. **Other items** includes remaining subfolders and files directly in that folder. Hovering uses the current scan without reading the disk again.
  - Right-click a segment or a list entry to copy its path, inspect properties, open its location or choose **Delete…**. Check the target and trash setting in the confirmation dialog before proceeding. The analyzer rescans after deletion. Aggregate segments and the center are not deletion targets. **Open in Panel** navigates to the selected folder. Use **Refresh** after changes.
  - Symbolic links are not followed. Each hard-linked name contributes its logical length, but allocated blocks count only at the first path visited. Folder metadata is excluded. Sparse files and compression can reduce allocation. Shared blocks, including APFS clones, may count more than once, so the total does not predict how much space deleting files would free.
- Open **File → Properties** for a file or folder to see its size and available permission details. For a folder, **Size Breakdown** lists the 7 largest files and subfolders by default. Change the limit (1–50) in **Preferences → Folders → Size breakdown**. Click **Apply** or **OK**, then reopen Properties. The extra **Other items** row combines the remaining entries. Permission information depends on the platform and filesystem.

## Use the terminal and file tools

- **Tools → Terminal** and the **Terminal** button open the integrated terminal. AmberCommander remembers the terminal's visibility and height for each window.
- **Tools → Calculator** accepts decimal, hexadecimal, and binary expressions.
- **Tools → Compare Files…** opens the highlighted local file from each panel in an external diff tool. Set the executable and optional arguments under **Preferences → Misc → File Comparison**.
- **Tools → Compare Matching Files by Content** marks files whose names match across the two panels and whose contents differ.
- Use **File → Create Symbolic Link…** or **Edit Symbolic Link…** for local symbolic links, and **Go → Go to Link Target** to open the target location.

## Customize the appearance

Use **View → Themes** or **Preferences → Appearance** to change the theme. **Icon style** offers **AmberFlat** and **AmberColor**. In **Preferences → Appearance → Status Bar**, you can hide the **Disk** and **JVM** meters and choose the clock display and time format.

- Set **UI Scale** under **Preferences → Appearance** from **90%** to **200%**. **Apply** or **OK** updates text and controls in the current session.
- Use **Toolbar**, **Command bar**, and **File types** in the **Icons** section to set icon sizes independently. When toolbar commands do not fit, look for the three-dot **More toolbar commands** button.

### Status bar and external drives

- **JVM** shows memory used by AmberCommander. Click it to open the system monitor, such as **Activity Monitor** on macOS or **Task Manager** on Windows.
- **Disk** shows used space and capacity for the current disk. Hover for used and free space. Click to open a system disk manager when one is available. Right-click for **Manage Disks…**, **Open Trash**, **Empty Trash…**, and **Eject Disk** where supported.
- The **clock** tooltip shows the time, date, and time zone. Click the clock to open system date and time settings.

To remove an external disk, right-click **Disk**, open **Eject Disk**, and choose the volume. When the device contains several mounted volumes, review the list and confirm before ejecting. On Linux, **Eject Disk** requires UDisks2 and `busctl`. If a volume is busy, close files and operations using it, then try again.

## Get help

Use **Help → Browse Issues** to look for an existing report or **Help → Report a Bug…** to open the bug report form. Include the steps to reproduce the problem and what you expected to happen. Use **Help → Debug Console** to review relevant logs and remove private information before adding them to the report.

Build details, Java and OS information, the changelog, and the licence are available in **About AmberCommander**.

### Troubleshooting

- **An image or PDF shows a file icon.** For thumbnails, make sure the file is local and its format is supported. If an image still uses its icon, try opening it with **F3** to check whether the file can be read.
- **A function key runs a system shortcut.** Check **Help → Keyboard Shortcuts** and try **Fn** with the function key on macOS. You can also change the binding under **Preferences → Shortcuts**.
- **The update check fails.** **Help → Check for Updates** tries the GitHub API and then the public release page. If both checks fail, use **Open Releases** when a browser is available, or open [AmberCommander Releases](https://github.com/mdraminski/ambercommander/releases) manually.
