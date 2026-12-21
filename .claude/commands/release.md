---
description: Build and publish a signed Game Vault release to sbebe.ch
---

1. Review the commits since the previous release. Use the requested version or confirm the release number if it hasn't been chosen. Increment both `versionName` and `versionCode` in `app/build.gradle.kts`.
2. Update `assets/index.html` with the new title, APK download filename, version/build badge, build date and release notes. Keep the link target `gamevault.apk` and retain earlier changes under **Earlier versions**.
3. Run `./gradlew publishRelease` once. It runs tests and lint, builds and checks the signed APK, packages the server ZIP, uploads the four files, and verifies the public download. See **Publishing the download page** in `README.md`.
4. Report the verified public link, version, build number, signed APK and server archive. If publishing fails, check the public page and APK before reporting status. Resolve the failure without bypassing verification.

For an explicitly local build, use `./gradlew assembleRelease`. For an upload rehearsal, use `./gradlew publishRelease -PstageOnly`.
