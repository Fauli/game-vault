---
description: Build the release APK
---

Build the release APK and update the download page changelog.

Steps to execute:
1. Check the git log since the last release to determine changelog entries
2. Ask the user if the version should be bumped (and to what)
3. If version changes, update `app/build.gradle.kts` (versionCode and versionName)
4. Run `./gradlew assembleRelease` to build the release APK
5. Report the path to the built APK (typically `app/build/outputs/apk/release/app-release.apk`)
6. Update `assets/index.html`:
   - Add a new version header (e.g., `<h4 style="color: #475569; font-size: 0.9rem; margin-bottom: 8px;">v1.2</h4>`) at the top of the changelog
   - Add the new changelog entries as `<li>` items in a `<ul>` below the header
   - Keep all previous version changelogs below (do NOT delete them)
   - Update the build date to today's date (format: "January 21, 2026")
   - Match the page title, download filename and version/build badge to the signed release. Keep the link target `gamevault.apk`.
7. Package the signed release following **Publishing the download page** in `README.md`. Include the hidden `assets/.htaccess` file in the server ZIP. Report the archive path.
8. When publishing, check the normal page URL and APK against the release files as described in the README.

If the build fails, report the error.
