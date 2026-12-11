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
| 2 | Wall off the core: guard test, core JSON, no clock reads | Next |
| 3 | Overlay model | Not needed: GhostMaps draws nothing itself |
| 4 | Screen model and core controller | |
| 5 | Ports with the suite's shared names | |
| 6 | Second host (desktop harness, then TAK-X) | |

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
| `ui/` | the panel: tabs, status line, breadcrumb, every row's text, colour, icon, buttons and menu, every tap and dialog and the engine call behind it (metered and not), and the toasts | `ui/UiGoldenTest` |
| `engine/` | whole sessions against a fake ATAK and repository: what GhostMaps asks ATAK to do, notifications, what the panel is given, files on disk and `installed.json` after every step, and the troubleshooting text | `engine/EngineGoldenTest` |
| `net/` | every GitHub request (path, encoding, headers) and answer for listings, conditional checks, branch changes, rate limits and downloads that resume, retry or fail; `tree.json` and `listing.properties` | `net/HttpGoldenTest` |

Regenerate on purpose with
`./gradlew testCivDebugUnitTest -Pghostmaps.golden.update=true` and read the
diff before committing.

Notes:

- The panel is Android code, so `ui/PaneText` (test code) transcribes
  `GhostMapsPane`'s text and decision rules line by line and reads the real
  `strings.xml` and `colors.xml`. Step 4 moves those rules into the core,
  which then has to produce the same golden text.
- JSON in the tests uses a copy of Android's own `org.json` (`app/src/testjson`,
  see its README), so the goldens show exactly the bytes the device writes.
  Step 2 replaces it with the core's own JSON code.
- Masked because the device or Java decides them, not GhostMaps: "N hours ago"
  past two hours (Android's DateUtils), the clock time in the rate-limit
  message, the date line `java.util.Properties` writes, Java's wording for a
  refused connection, and where a cancelled download stopped.
- Test ZIPs are written uncompressed with a fixed date so their bytes and git
  SHAs are the same on every machine.
