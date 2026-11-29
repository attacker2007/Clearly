# Versioning & Release Rules

Clearly follows **Semantic Versioning (SemVer)** paired with a monotonically increasing Android `versionCode`.

## Single Source of Truth

All version metadata lives in [`version.properties`](version.properties):

```properties
VERSION_CODE=1
VERSION_NAME=0.1.0-beta.1
```

`app/build.gradle.kts` reads `versionCode` and `versionName` directly from this file. Never hardcode version numbers elsewhere.

## Version Format

`MAJOR.MINOR.PATCH[-PRERELEASE.N]`

### Beta Phase (`0.x.y-beta.N`)
While Clearly is in beta:
- **Initial beta**: `0.1.0-beta.1`
- **Bug fixes / polish within a beta**: increment the beta counter (`0.1.0-beta.2`, `0.1.0-beta.3`).
- **New beta feature set**: increment `MINOR` and reset beta counter (`0.2.0-beta.1`).
- **Git tag**: `v<VERSION_NAME>` (e.g. `v0.1.0-beta.1`).
- **GitHub Release**: Always marked as **Pre-release**.

### Stable Releases (`1.0.0`+)
Once Clearly graduates from beta:
- **`MAJOR`**: Breaking changes to storage format, architecture, or major product milestones (`1.0.0`, `2.0.0`).
- **`MINOR`**: New backward-compatible features (`1.1.0`, `1.2.0`).
- **`PATCH`**: Backward-compatible bug fixes (`1.0.1`, `1.0.2`).
- **Release candidates** (optional): `1.0.0-rc.1`.
- **GitHub Release**: Marked as **Latest release** (non-prerelease).

## Android `versionCode` Rules

1. `VERSION_CODE` **must strictly increase by `+1`** for every published APK (`1`, `2`, `3`, …), including beta and hotfix releases.
2. Never reuse or decrease `VERSION_CODE`; Android requires a higher integer to install updates over an existing installation.

## APK Naming Convention

Every published release asset is named:

```text
Clearly-v<VERSION_NAME>.apk
```

Example: `Clearly-v0.1.0-beta.1.apk`

## Release Checklist

1. Update `VERSION_CODE` (+1) and `VERSION_NAME` in `version.properties`.
2. Verify unit tests and build pass:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
3. Commit the version bump:
   ```bash
   git add version.properties
   git commit -m "chore(release): bump version to v<VERSION_NAME>"
   ```
4. Create and push the matching annotated tag:
   ```bash
   git tag -a v<VERSION_NAME> -m "Release v<VERSION_NAME>"
   git push origin main --follow-tags
   ```
5. GitHub Actions (`.github/workflows/release.yml`) automatically verifies the tag against `version.properties`, runs tests, builds the APK, and publishes the GitHub Release (or Pre-release for `-beta` / `-alpha` / `-rc` tags).
