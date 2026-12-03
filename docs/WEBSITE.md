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

## GitHub Pages — configured, not published

The repository's Pages setting is configured to **GitHub Actions** (`build_type: workflow`).
The settings API reported `status: null`, with no `github-pages` deployments after
configuration. No website files have been pushed or published.

`.github/workflows/pages.yml` has **no automatic trigger**. Even a push of this
website will not deploy it. A manual run defaults to `publish: false`: it checks
and uploads an artifact, without running the deployment job.

When publication is explicitly approved later:

1. Commit and push the reviewed website and workflow to the repository's default
   branch (`fork` is the AmberCommander remote in this checkout; `origin` is
   muCommander upstream).
2. Confirm **Settings → Pages → Source → GitHub Actions** (already configured).
   Keep the GitHub Pages environment restricted to the intended publishing branch
   and add a required reviewer if the repository plan allows.
3. Run **AmberCommander website (manual only)** from that branch, explicitly
   selecting `publish: true`.
4. Review the returned deployment URL. The expected project-site path is
   `https://mdraminski.github.io/ambercommander/`.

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
- Disk usage, JVM memory and date/time enabled in every capture.

`tools/website/CaptureShowcase.java` is a development-only Java agent for capturing
the application's own Swing components. It never ships in the application or
website artifact. Regenerate with `python3 tools/website/capture_showcase.py` on macOS, with a
packaged `build/AmberCommander.app` containing the JDK 21 tools. The helper uses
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
