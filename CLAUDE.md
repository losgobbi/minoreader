# Commit messages

Write a descriptive commit message: a short summary line, then a blank
line, then a body explaining what changed and why. Never leave the body
empty — a one-line commit message is not acceptable, even for small changes.

# Test coverage

Any added feature or bug fix needs unit test coverage: add a new test or
update an existing one. Cover desktop, Android, or both depending on which
targets the change actually affects — don't add tests for a platform the
change doesn't touch.

# Verify before finishing

After any change, actually build/test it — `:composeApp:compileKotlinDesktop`
at minimum, or the relevant test task — before considering the task done.
Don't reason that it should compile; run it.

# Database migrations (SQLDelight)

A schema change to `Feed.sq` / `Article.sq` / `Blacklist.sq` needs a new
`N.sqm` migration file alongside it (see `db/1.sqm`). Editing the `.sq`
schema without adding a migration breaks existing installs' upgrade path.

# Sync coverage

Any new persisted state must be deliberately considered for sync, not just
added to the local DB. The merge model (`SyncState`/`SyncMerger`) is a
grow-only union for read state, and last-writer-wins + union-on-tie for
favorites/feeds/muted words. A new field that isn't added there silently
never syncs across devices.

# Platform code (expect/actual)

`commonMain` stays platform-agnostic. Code needing platform APIs goes
through `expect/actual` (as already used for the SQL driver, date parsing,
`UrlOpener`) or into `jvmShared` if it's JVM-only but shared by Android and
desktop both.

# CI / Action environment limits

The GitHub Action sandbox has no Android emulator or device. Android
verification there is limited to `:composeApp:testDebugUnitTest` (local
JVM) — don't assume `installDebug` or instrumented tests are runnable.
