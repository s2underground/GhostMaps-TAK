# GhostMaps core refactor

GhostMaps is being split into a plain-Java **core** (all decisions, text and
file formats) and a thin **host** layer (ATAK today; a desktop harness and
TAK-X later), following the suite-wide plan and Blast's finished refactor
(`s2underground/Blast-TAK`, branch `core-refactor`, `docs/CORE.md`).

Rules: no visible change for users; one commit per step on `core-refactor`;
all tests green at every step; each step is device-tested before the next.

## Steps

| Step | What | Status |
|---|---|---|
| 0 | Inventory | Done (Nov 2026). The 1.0 design already keeps `core/`, `net/`, `engine/` and `ui/RowBuilder` free of Android and ATAK. |
| 1 | Golden tests that lock today's behaviour (tests only) | Done |
| 2 | Wall off the core: guard test, core JSON, no clock reads | Done |
| 3 | Overlay model | Not needed: GhostMaps draws nothing itself |
| 4 | Screen model and core controller | Done |
| 5 | Ports with the suite's shared names | Done |
| 6 | Second host (desktop harness, then TAK-X) | Next |

## Step 1: golden files

Everything GhostMaps produces for fixed inputs is written as text to
`app/src/test/resources/golden/`. A test fails on any difference, so later
steps can't change what users see or what lands on the device without the
diff showing it. Each generator runs twice, in US English/UTC and in
Turkish/Nepal (+05:45); both runs must match, which proves the output
doesn't depend on the device's language or time zone.

| Folder | Locks | Test |
|---|---|---|
| `core/` | file-name parsing (every name in the three captured listings plus odd shapes), catalogue/search/folders for Oct 28, Oct 28 pm and Oct 29, every update decision between them plus one hand-made case per outcome, `installed.json` writing, v1 migration and corruption recovery, the small helpers | `core/CoreGoldenTest` |
| `ui/` | the panel: tabs, status line, breadcrumb, every row's text, colour, icon, buttons and menu, every tap and dialog and the engine call behind it (metered and not), and the toasts | `core/app/UiGoldenTest` (was `ui/UiGoldenTest`) |
| `engine/` | whole sessions against a fake ATAK and repository: what GhostMaps asks ATAK to do, notifications, what the panel is given, files on disk and `installed.json` after every step, and the troubleshooting text | `core/engine/EngineGoldenTest` (was `engine/EngineGoldenTest`) |
| `net/` | every GitHub request (path, encoding, headers) and answer for listings, conditional checks, branch changes, rate limits and downloads that resume, retry or fail; `tree.json` and `listing.properties` | `net/HttpGoldenTest` |

Regenerate on purpose with
`./gradlew testCivDebugUnitTest -Pghostmaps.golden.update=true` and read the
diff before committing.

Notes:

- The panel was Android code, so in step 1 `ui/PaneText` (test code)
  transcribed `GhostMapsPane`'s text and decision rules line by line and
  read the real `strings.xml` and `colors.xml`. Step 4 moved those rules into
  the core, and the core produces the same golden text (see below).
- The goldens were made with a test copy of Android's own `org.json`, so they
  show exactly the bytes the device writes; since step 2 the core uses that
  same code (`core/json`), and the goldens didn't change.
- Masked because the device or Java decides them, not GhostMaps: "N hours ago"
  past two hours (Android's DateUtils), the clock time in the rate-limit
  message, the date line `java.util.Properties` writes, Java's wording for a
  refused connection, and where a cancelled download stopped.
- Test ZIPs are written uncompressed with a fixed date so their bytes and git
  SHAs are the same on every machine.

## Step 2: the core is walled off

- `core/CoreBoundaryTest` (copied from Blast) fails if anything in `core/`
  uses Android, ATAK, TAK-X, Swing/AWT, `org.json` or the plugin's other
  packages, formats numbers, dates or case without an explicit locale or
  zone, reads the clock, or uses Java library parts newer than Android 5.
- The `coreJava8` Gradle task compiles `core/` alone with `javac --release 8`
  and no classpath before every unit test run, so the core needs nothing but
  plain Java 8.
- `core/json` is Android's own `org.json` (Apache 2.0, see
  `THIRD-PARTY-NOTICES.md`), used by the core and the GitHub client instead
  of the copy built into Android. TAK-X and desktop hosts don't have one.
  installed.json, tree.json and every golden file are byte-for-byte unchanged.
- The core no longer reads the clock: `Clock.SYSTEM` moved to the ATAK host
  as `atak/DeviceClock`.
- Left for later steps on purpose: `net/RepoClient` formats the rate-limit
  reset time in the device's language and zone (that is wanted on screen;
  step 4/5 decides where it lives), and `ui/GhostMapsPane` still reads the
  clock for "checked N min ago" (it moves into the core in step 4 with the
  clock passed in).

## Step 4: the panel is in the core

The panel's words and decisions now live in `core/app`, following Blast's
pattern (state in a controller, `frame()` for what to draw, `tap()` /
`choose()` returning an `Outcome`):

- `core/screen`: Blast's generic screen items (copied; `Tone` and
  `Button.Kind` trimmed to GhostMaps' colour roles, `Button` gained a
  screen-reader `description`), plus GhostMaps' own `Tabs` and `FileRow`
  (section, up, folder or file line: icon id, title, detail, status and its
  tone, progress, two buttons, menu, tap action, description).
- `core/app/GhostMapsApp`: holds the tab, folder and filter and the latest
  `Snapshot`. `frame()` gives the tabs, toolbar, filter box, breadcrumb,
  status line and rows. `tap(action, values)` takes every tab, toolbar,
  filter, breadcrumb, row, button and menu tap; `choose(dialog, action,
  values)` takes dialog buttons. The `Outcome` says what the host does, in
  order: toast, dialog, menu by the tapped line, filter box text, engine
  `Command`, fly the map, troubleshooting report, redraw. The engine stays
  as it was (asynchronous); the host hands it each `Command`.
- `core/app/GhostMapsText`: every word the panel, its dialogs and the
  plugin's toasts show, moved from `strings.xml` unchanged (only `app_name`
  and `app_desc`, which ATAK reads from the manifest, stay there). Numbers
  are formatted with `Locale.US`, so devices set to a language with other
  digits now show the same digits as the English text around them.
- `core/app/RowBuilder` (moved from `ui/`), `core/Snapshot` (from
  `engine/`) and `core/Listing` (from `net/RepoSource`) are core now.
- Ports added: `core/port/Network` (is the connection metered; ATAK:
  `atak/AtakNetwork`) and `core/port/RelativeTime` ("3 hours ago" in the
  device's words past two hours; ATAK: Android's `DateUtils`). The clock
  comes in through `core/Clock`, so the pane no longer reads it.
- `ui/GhostMapsPane` only draws: it maps tones, button kinds and icon ids
  to ATAK's colours and pictures, shows the core's dialogs and menus and
  runs its commands. `GhostMapsPlugin`'s toasts come from the core too.
- `core/app/UiGoldenTest` now draws the core's frames and carries out its
  outcomes through a text host (`FrameText`) with the ATAK pane's colour
  and icon choices. All four `ui/` golden files are byte-for-byte the files
  step 1 recorded from the old pane, which shows the panel looks and acts
  the same. `GhostMapsAppTest` covers the controller paths the goldens
  don't walk (tab and folder moves, the filter box, the toolbar, taps on
  rows that have gone).
- A menu or button tap names its row by identity (repository path, record
  id or folder), so a tap that arrives after the list changed acts on that
  row as it is now, or does nothing if the row has gone.

## Step 5: ports with the suite's shared names

Everything GhostMaps decides is now in `core/`, guarded by
`CoreBoundaryTest` and compiled alone by `coreJava8`. The engine moved in
(`core/engine/GhostMapsEngine`, `Tuning`): it is plain Java and already
talked to the device only through interfaces, which are now the core's
ports, named as in the suite plan:

| Port (`core/port`) | Was | What the host provides | ATAK |
|---|---|---|---|
| `Layers` | `engine/Platform` | the host app's map layers and icon sets: probe, load and unload a layer, add and remove an icon set, canonical paths | `atak/AtakLayers` |
| `Net` (+ `CancelToken`) | `net/RepoSource`, `net/CancelToken` | the repository listing and downloads | `net/RepoClient` |
| `Files` | three `File` arguments | GhostMaps' data folder and install folder | `GhostMapsPlugin` (atak/tools/ghostmaps, atak/GhostMaps) |
| `Clock` | `core/Clock` | the time | `atak/DeviceClock` |
| `Log` | `engine/EngineLog` | a log | `atak/AtakLog` |
| `Network` | (step 4) | is the connection metered | `atak/AtakNetwork` |
| `RelativeTime` | (step 4) | "3 hours ago" in the device's words | Android's `DateUtils` |

- `net/RepoClient` stays outside the core on purpose: it does the network
  and disk I/O and uses only `java.net`, so every Java host (ATAK, a
  desktop, TAK-X) can use it as it is. It also shows the rate-limit reset
  time in the device's own clock format, which is right for the host side
  (the step 2 note left this open). Its short error reasons moved into the
  core (`core/Failures`), since the engine shows them too.
- `CancelToken` no longer holds an `HttpURLConnection`: the downloader
  attaches its own stop action (RepoClient: disconnect).
- No `MapControl` port: flying the map to a layer is an `Outcome` the host
  carries out (`Outcome.flyTo`, as in Blast).
- The panel's controller and the engine stay separate: the engine runs
  downloads in the background and publishes snapshots, the host passes
  them to `GhostMapsApp.show()` and hands its `Command`s to the engine.
- No file format, request or text changed: every golden file is the same,
  171 tests.
