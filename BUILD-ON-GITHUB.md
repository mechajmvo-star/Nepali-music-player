# Build the APK from an Android phone using GitHub Actions

1. Create a GitHub repository and upload the **contents** of this project folder (not the outer folder itself).
2. Open the repository's **Actions** tab.
3. Select **Build Nepali Music Player APK** and tap **Run workflow** (or push to `main`).
4. Open the running workflow. Wait for the build to finish.
5. Under **Artifacts**, download `nepali-music-player-debug-apk`.
6. Extract the downloaded artifact ZIP and install `app-debug.apk` on your Android phone.

The first build may fail because the source has not yet been compiled or tested. If it fails, open the build log and share the **first actual error block** (not just the final `BUILD FAILED` line) so the source can be corrected.

This workflow builds a debug APK for testing. A Play Store release needs a separately managed signing key.
