# AmberCommander website

The landing page is `docs/index.html`. It is a buildless static site: HTML, CSS,
and a small gallery script, with no external runtime dependencies, fonts,
analytics or third-party requests. The existing User Guide and README image
remain in place.

## Preview locally

From the repository root:

```sh
python3 tools/website/check_site.py
node --check docs/assets/site.js
python3 -m http.server 8765 --bind 127.0.0.1 --directory docs
```

Open <http://127.0.0.1:8765/>. Stop the server with Ctrl+C.
The page also works as a local file; JavaScript enables gallery selection and
the enlarged-image dialog. Without JavaScript, the main content, download links
and direct screenshot links remain available.

## GitHub Pages

[The project website](https://mdraminski.github.io/ambercommander/) is hosted on
GitHub Pages. `.github/workflows/pages.yml` validates and publishes the website
when a push to the default branch (`ambercommander/initial-release`) changes
files in `docs/`. Update the workflow's branch filter if the default branch is
renamed.

To redeploy manually, run **AmberCommander website** from the default branch
with `publish: true`. A manual run with the default `publish: false` validates
and uploads an artifact for review.

The same workflow updates the [GitHub Pages mirror](https://mdraminski.github.io/ambercommander-mirror/)
with the validated source commit. The mirror publishes its own artifact from
that commit’s `docs/` directory.

The deployed artifact includes only `index.html`, `.nojekyll`, and `assets/`.
No domain purchase, external hosting account or site generator is needed.
All asset paths are relative, so the project-site subdirectory works.

## Content maintenance

The page is written in English, matching README and User Guide. The source of
product claims is `README.md`, `CHANGELOG.md` and `docs/USER_GUIDE.md`.
Keep release highlights and the download version aligned with those files.
Unreleased and planned work must stay explicitly labelled.
Links to README, changelog, guide and licence use the current project branch;
update them if that branch is renamed. OS download cards intentionally link to
the release's package selector, rather than guessing artifact filenames.

## Screenshots

`assets/screenshots/` contains actual Swing renders from the packaged macOS
application, using an isolated preferences directory and synthetic showcase
files. These are application UI captures, not recreated HTML or AI mockups.
Native macOS window decorations are omitted. The sample landscape SVGs are
procedural demo artwork, not shipped product content. Disk and memory meters
show live values from the capture environment.

Required coverage:

- Amber Dark + AmberFlat and AmberColor.
- Amber Light + AmberFlat and AmberColor.
- Calculated folder sizes with the relative color scale.
- Thumbnails, formatted Markdown Quick View and folder Properties/Size Breakdown.
- Color-coded folder sizes, filtering and an on-demand animation of folder tab reordering.
- Viewer syntax colors, a calculator result and simultaneous background copy/delete.
- Disk usage, JVM memory and date/time enabled in every capture.

`tools/website/CaptureShowcase.java` is a development-only Java agent for capturing
the application's own Swing components. It never ships in the application or
website artifact. Regenerate with `python3 tools/website/capture_showcase.py` on macOS, with a
packaged `build/AmberCommander.app` containing the JDK 21 tools. Pass
`--app /Applications/AmberCommander.app` to use an installed package or
`--output /tmp/amber-captures` to inspect the captures before replacing assets.
The hero thumbnail image is kept separately from the gallery captures. The helper uses
a temporary showcase and preferences directory, limits runtime to 90 seconds,
and exits the capture instance when finished. To replace only Quick View, use
`python3 tools/website/capture_showcase.py --only-quick-view`. The capture
explicitly activates the source pane and waits for rendered Markdown content;
it refuses to save an empty preview.

## Verification in this task

- Local section anchors, asset references and all seven PNG gallery files passed
  `python3 tools/website/check_site.py`.
- `node --check docs/assets/site.js` passed.
- Application captures were visually inspected, including Properties, Markdown
  Quick View, Thumbnails, and both light/dark icon combinations.
- Browser preview and responsive interaction checks remain unverified: the
  environment's browser policy blocked localhost preview. No alternate browser
  route was used. Review desktop/mobile layout and gallery interactions before
  publication.
