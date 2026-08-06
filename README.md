# minoreader

A multiplatform RSS reader built with Kotlin Multiplatform + Compose Multiplatform, running on
**Android** and **Linux desktop** (JVM). Local-first — each device keeps its own SQLite database —
with **optional** cross-device sync through a private GitHub repo (no server of your own).

Package: `org.dev.minoreader`

## Features

- Add RSS/Atom feeds, each tagged with a category.
- One-line title feed with per-category color coding, filterable by category.
- Mark as read (leaves the feed) and favorite; **Read** (history) and **Favorites** tabs.
- Full-text search across all articles (title + excerpt).
- Muted words: hide unread/search items whose title contains any blocked word.
- In-app reader: extracts and renders the full article as native Compose (headings, paragraphs,
  bold/italic, clickable links, lists, quotes, code). Article images render inline (Coil), with a
  tappable link fallback. "Open original" opens the page in the system browser.
- **Optional cross-device sync** of read state, favorites, feeds and muted words via your own
  private GitHub repo (see below).
- AI summaries are planned (a disabled button is already in place).

## Sync (optional)

Off by default. Enable it in **Settings → Sync** by entering a private GitHub repo (owner + name)
and a fine-grained token — no backend of your own, no cost, your data stays in your account.

**What syncs:** read state, favorites, feeds (subscriptions + categories) and muted words. The
article cache is **not** synced — each device re-fetches article bodies on demand.

**How it works.** The app keeps a single small `state.json` in the repo, read/written through the
GitHub Contents API. Each sync **pulls** that blob, **merges** it with the local database,
**applies** the result, and **pushes** it back. The file's git blob SHA is used as an optimistic
lock, so a stale write is rejected and retried instead of clobbering a change made elsewhere.

**Merge model** (tuned for one-device-at-a-time use; article state keyed by `guid`, feeds by `url`):

- **read** — a grow-only **union** (read anywhere ⇒ read everywhere); self-healing.
- **favorites / feeds / muted words** — whole-set **last-writer-wins** by timestamp, **unioned on
  a tie** (and on a device's first sync) so combining two devices never drops either side's data.

**When it syncs:** on app open/foreground, shortly after each edit (debounced), and when leaving
(background/close). Android hands the background push to WorkManager, so it completes even if the
process is killed and waits for connectivity.

**Token storage:** encrypted with an Android Keystore key on Android; a `0600` file in the app
data dir on desktop.

**Limitation:** read state only converges for articles both devices have actually fetched — RSS
feeds serve only recent items, so an article one device never downloaded can't be marked read there.

The implementation lives in the `sync/` package (`SyncState`, `SyncMerger`, `SyncService`,
`GitHubSyncBackend`), covered by unit tests in `commonTest`.

## Stack

- **UI:** Compose Multiplatform (Material 3), single codebase in `commonMain`.
- **Database:** SQLDelight (SQLite; Android/JDBC drivers via `SqlDriverFactory`).
- **RSS:** `com.prof18.rssparser` (KMP).
- **Article extraction:** jsoup (in the `jvmShared` source set) + a main-content heuristic →
  a neutral `ContentBlock` model → Compose renderer in `commonMain`.
- **Images:** Coil 3 (OkHttp engine).
- **Sync:** GitHub Contents API over OkHttp, `kotlinx.serialization` for the blob; Android Keystore
  (token), WorkManager + `lifecycle-process` (background/foreground triggers).
- **DI:** Koin.
- **Navigation:** simple state (a sealed `Screen`).

## Architecture (`composeApp/`)

```
commonMain/  UI (ui/), data (data/), rss/, reader/, sync/, di/, util/, platform/ + sqldelight/ (.sq)
androidMain/ MainActivity, MinoApp (Application + Koin), Android driver/opener/secure store
desktopMain/ main.kt (Koin + Window), desktop driver/opener/secure store, resources/ (window icon)
jvmShared/   JsoupArticleExtractor + GitHubSyncBackend (JVM-only; shared by android + desktop)
commonTest/  shared unit tests (db, search, helpers, sync); desktopTest/ has JVM-only tests
```

Platform seams use `expect/actual`: the SQLite driver, `currentTimeMillis`/`parseFeedDate`,
`formatDate`, and `UrlOpener`. Android and desktop are both JVM, so the `actual`s use `java.time`.

## Build & run

Requires a JDK 17+ and, for Android, the Android SDK (`local.properties` → `sdk.dir`).

```bash
# Tests (run on the desktop/JVM, no emulator)
./gradlew :composeApp:desktopTest

# Android (debug)
./gradlew :composeApp:assembleDebug        # -> composeApp/build/outputs/apk/debug/
./gradlew :composeApp:installDebug         # with a device/emulator connected

# Desktop: build + run the packaged app (bundled JRE, correct HiDPI scale)
./gradlew :composeApp:runDistributable
# ...or quick dev run (blocks the terminal while the window is open)
./gradlew :composeApp:run
```

The desktop database lives at `~/.local/share/minoreader/minoreader.db`.

### Install as an app on Ubuntu (dock icon)

Installs the packaged app under `~/.local` and creates a `.desktop` entry + icon (no root), so it
shows up in GNOME Activities and can be pinned to the dock:

```bash
./install.sh          # builds the app, installs under ~/.local, creates the entry + icon
./uninstall.sh        # removes it (keeps the database)
```

Packaging (jpackage) needs a **full JDK with `jlink`** — a JRE alone fails at
`:composeApp:checkRuntime`. `install.sh` auto-detects a suitable JDK; if none is found, install
one with `sudo apt install openjdk-21-jdk` (or run `JAVA_HOME=/path/to/jdk ./install.sh`).

> **HiDPI:** running the plain uber-jar with `java -jar` can render at 1x on HiDPI screens. Use
> the packaged app (above), or pass the scale: `GDK_SCALE=2 java -jar <jar>`.
