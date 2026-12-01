# AmberCommander branding

`ambercommander.png` is the approved transparent master artwork. `logo-prompt.txt` records its generation prompt. The application is an independent fork based on muCommander; existing copyright and license notices remain in place.

From the repository root, regenerate all application icons using a JDK (no additional libraries):

```sh
java -Djava.awt.headless=true tools/GenerateBranding.java
```

The exporter creates the macOS ICNS (including 1024 px and Retina representations), Windows ICO (16–256 px), Linux PNG/hicolor icons (16–1024 px), and Java window icons. Internal Java module names and resource paths remain compatible with upstream.

The splash screen is rendered by `SplashScreen` using the approved logo and display-scaled text. It includes the AmberCommander name, current build version, the author Michal Draminski, startup status, and muCommander attribution.

Packages use the AmberCommander name and the macOS bundle identifier `io.github.mdraminski.ambercommander`. Default settings are separate from muCommander: `~/Library/Preferences/AmberCommander` on macOS, `%APPDATA%/AmberCommander` on Windows, and `~/.ambercommander` (or `$XDG_CONFIG_HOME/ambercommander`) on Linux. Existing settings can be selected explicitly with the preferences command-line option.

The repository and release-check URLs currently point to `mdraminski/mucommander`; no repository rename or publication is required by these changes. AmberCommander uses its own version numbering, starting at 0.1.0.
