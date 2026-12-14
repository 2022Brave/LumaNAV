# Development version naming

The phone development OTA uses `app/dev-version.txt` for the visible semantic version. Increment patch for fixes, minor for feature groups, and major for major incompatible changes. Bump it deliberately when preparing a new user-facing release. Multiple CI builds can share a visible version during development; the GitHub run number identifies the exact build and `versionCode` determines upgrade eligibility.

Keep the existing increasing epoch-derived Android versionCode, application ID, permanent signing key, development manifest path and unique `dev-<run_id>` release tag. The debug APK, manifest, release title and APK filename use the same display version. The existing stable release workflow keeps its previous naming unless separately migrated. Never replace the internal versionCode with a semantic version.
