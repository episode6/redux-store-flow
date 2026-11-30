# ChangeLog

## v1.1.10 - Unreleased

## v1.1.9 - Released 11/30/2026

- Fix `SideEffectMiddleware` relaying actions to side effects out of order: each action was relayed from a coroutine of its own, so on a dispatcher that doesn't start coroutines in launch order (a multi-threaded one, or an unconfined one — `runStoreTest`'s default — when dispatches arrive from several threads) a side effect could receive action B before action A although the reducer took A first. A single coroutine fed by an unlimited channel now relays every action, so side effects receive actions in exactly the order they were reduced on any dispatcher. Actions were never lost, only reordered

## v1.1.8 - Released 08/16/2026

- Release artifacts are now signed with a dedicated RSA 4096 signing subkey
  (`3EBBA2410EE1077E`) at SHA-512, instead of the release key's 2048-bit primary. The key
  itself is unchanged — same fingerprint `44ECBAD7477AB9D83840B17230B38AEA76ADCF72`, same
  identity — so `gpg --verify` names the same signer and every previously published
  signature still verifies; only the subkey id differs. If verification reports a missing
  public key, refresh your copy from `keyserver.ubuntu.com` or `keys.openpgp.org`
- Add a root `project-icon.svg` (the per-project sidebar icon convention used by the
  Collins session manager) — a redux dispatch loop around a state flow
- CI: snapshot publishes now use Maven's timestamped unique-snapshot protocol (new
  `scripts/upload-snapshots.py`, ported from tacita — uploads timestamped filenames and
  re-PUTs each module's `maven-metadata.xml` with an incremented buildNumber). The
  previous plain PUTs of non-unique snapshot filenames only registered on a version's
  first publish; sonatype central accepted but never served later republishes, so a
  republished `-SNAPSHOT` version kept serving its first build's bytes
- Remove legacy Jenkinsfile (CI runs entirely on GitHub Actions)

## v1.1.7 - Released 07/11/2026

- Fix composable `StoreFlow.collectAsState` rendering its first frame from stale state: it now seeds compose with the store's current `state` instead of the construction-time `initialState`
- Move version name source of truth into `self.versions.toml` (build.gradle.kts, `ship-release.py` and release skills now read it from there)

## v1.1.6 - Released 06/20/2026

- Modernized Gradle configuration: replaced deprecated function calls and patterns with modern equivalents (Task Configuration Avoidance, Kotlin 2.0 `compilerOptions` DSL, and `layout.buildDirectory`).

## v1.1.5 - Released 06/19/2026

- Attempting to fix site deployment issue.

## v1.1.4 - Released 06/19/2026

- CI: Fix snapshot artifact detection and upload in `publish-artifacts` workflow.

## v1.1.3 - Released 06/18/2026

## v1.1.2 - Released 06/16/2026

- Fix release publication workflow to include missing linux-x64 and windows-x64 artifacts.

## v1.1.1 - Released 06/15/2026

- Fix publication failure from v1.1.0 ([711a9c2](https://github.com/episode6/redux-store-flow/commit/711a9c2803e40f5aa6feaef99193a0f473c92d45))

## v1.1.0 - Released 06/15/2026

- CI: Use gradle/actions/setup-gradle@v6 and actions/setup-java@v5 (Azul Zulu); enable enhanced Gradle caching in GitHub workflows
- Added GitHub Actions workflow and local script (`scripts/verify-docs-updated.sh`) for verifying documentation updates on pull requests.
- Upgraded Kotlin to 2.4.0
- Added Compose Compiler plugin to the build for Kotlin 2.x support.
- Upgraded Gradle to 9.5.1
- Upgraded Coroutines to 1.11.0
- Upgraded Compose Multiplatform to 1.11.1
- Upgraded Turbine to 1.2.1 and fixed tests related to `turbineScope` requirement
- Upgraded JVM target and source compatibility to Java 17
- Added support for new Kotlin Multiplatform targets: `linuxArm64`, `wasmJs`, and `wasmWasi`
- Removed support for Apple Intel (x64) targets: `iosX64`, `macosX64`, `tvosX64`, and `watchosX64`
- Fixed "Default Kotlin Hierarchy Template Not Applied Correctly" build warnings

## v1.0.1 - Released 11/13/2022

- Fix for composable StoreFlow.collectAsState - remember mapped flows

## v1.0.0 - Released 10/04/2022

- First release
