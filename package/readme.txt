AmberCommander is an independent fork based on muCommander, maintained by Michal Draminski.
It incorporates selected features from trolCommander and has its own development roadmap.
Project: https://github.com/mdraminski/ambercommander
Original authors and third-party license notices are listed in license.txt.


           _____                           _
 _____ _ _|     |___ _____ _____ ___ ___ _| |___ ___
|     | | |   --| . |     |     | .'|   | . | -_|  _|
|_|_|_|___|_____|___|_|_|_|_|_|_|__,|_|_|___|___|_| 


------------------
AmberCommander v0.5.0
------------------

AmberCommander is a lightweight, cross-platform file manager with a dual-pane interface.
It runs on any operating system with Java support (macOS, Windows, Linux, *BSD, Solaris...).

Please visit the AmberCommander project page on GitHub (https://github.com/mdraminski/ambercommander) to ask questions,
suggest features, report a bug or browse documentation. Your feedback is always welcome!

Project website: https://ambercommander.eu/


Requirements
------------

The macOS DMG, Windows MSI and ARM64 ZIP, and Linux DEB and RPM packages include a
Java 21 runtime.

The Linux TGZ requires a separate Java 21 runtime. The ambercommander launcher
uses Java from JAVA_HOME when set and available, or from PATH otherwise.


What's new in 0.5.0
-------------------

- Explore disk usage with an interactive sunburst chart. Compare allocated space and logical file sizes,
  navigate with the path bar and hover over a folder to see its five largest subfolders.
- Choose how many items Size Breakdown shows in folder Properties. Track and stop folder size calculations
  independently in each panel while keeping completed results.
- Open local files with another application on macOS, Windows and Linux. Share one or more files through
  the system share picker on macOS and Windows.
- Compare your installed version with the latest release in Check for Updates.
- Open files and folders more reliably when the pointer moves slightly during a double-click.
- Read Batch Rename previews more easily and see growing file counts and byte totals during folder scans.

Full changelog: https://github.com/mdraminski/ambercommander/blob/HEAD/CHANGELOG.md

Known issues:
- Some translations may not be up-to-date.
- Authentication issues when using several sets of credentials (login/password) for the same server.
- Untrusted HTTPS connections are allowed without a warning.
- Need to enable NTLM authentication manually in order to authenticate to Samba >= 4.5. This is done by adding 'ntlm auth = yes' to smb.conf.
- macOS: issues with browsing Documents/Desktop/Downloads may be solved by resetting Security and Privacy settings.
  See https://github.com/mucommander/mucommander/wiki/Reset-Security-&-Privacy-Settings-on-macOS for more details.
- macOS: AmberCommander may not start on older versions of macOS due to incompatibility of the bundled JRE.
- macOS: "Do you want the application "AmberCommander.app" to accept incoming network connections?" dialog keeps popping
  up on startup even if the dialog has been previously accepted (ticket #339), when 'Bonjour' support is enabled.
- macOS: some keyboard shortcuts may conflict with global system shortcuts.
- Installing the deb package on Debian < 12 fails with: "error: archive ... uses unknown compression for member 'control.tar.zst', giving up".
  A possible workaround is described in: https://unix.stackexchange.com/a/745467.

License
-------

Copyright (C) 2026 Michal Draminski for original AmberCommander contributions.
AmberCommander is distributed under the GNU General Public License, version 3
or later. See license.txt for the license text and third-party notices.

Credits
-------

Based on muCommander by Maxence Bernard, Nicolas Rinaudo, Arik Hadas and
other contributors, with features adapted from trolCommander by Oleg
Trifonov and contributors. Original authors retain credit for their work.

Many thanks to all active and past contributors (https://github.com/mucommander/mucommander/graphs/contributors) and all of you who suggested new features, reported bugs, or sent warm emails to the project!


Command Line Interface
----------------------

AmberCommander comes with a few command line switches.
The following options are available:
 -a FILE, --assoc FILE             Load associations from FILE.
 -b FILE, --bookmarks FILE         Load bookmarks from FILE.
 -c FILE, --configuration FILE     Load configuration from FILE
 -C FILE, --commandbar FILE        Load command bar from FILE.
 -e FOLDER, --extensions FOLDER    Load extensions from FOLDER.
 -f FILE, --commands FILE          Load custom commands from FILE.
 -i, --ignore-warnings             Do not fail on warnings (default).
 -k FILE, --keymap FILE            Load keymap from FILE
 -p FOLDER, --preferences FOLDER   Store configuration files in FOLDER
 -S, --silent                      Do not print verbose error messages
 -s FILE, --shell-history FILE     Load shell history from FILE
 -t FILE, --toolbar FILE           Load toolbar from FILE
 -u FILE, --credentials FILE       Load credentials from FILE
 -h, --help                        Print the help text and exit
 -v, --version                     Print the version and exit
 -V, --verbose                     Print verbose error messages (default)
 -w, --fail-on-warnings            Quits when a warning is encountered during
                                   the boot process.

In addition to these, AmberCommander will interpret anything that comes after the last switch as a URI and load it in
its windows.
So for example:

 mucommander -b ~/.bookmarks.xml ftp://user@myftp.com ~/dev http://slashdot.org

Will:
 - read bookmarks from ~/bookmarks.xml
 - load a connection to myftp.com in the left panel of the main window
 - load ~/dev in the right panel of the main window
 - open a second window and load http://slashdot.org in its left panel
 - load the default directory in the second window's fourth panel


Documentation
-------------

Documentation on how to use, customize and extend AmberCommander is available at:
https://github.com/mucommander/mucommander/wiki

