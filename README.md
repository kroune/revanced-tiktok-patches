# ReVanced TikTok patches

A public ReVanced patch bundle based on the [upstream patches](https://gitlab.com/revanced/revanced-patches), with TikTok fixes tested on recent app versions.

## Use in ReVanced Manager

1. Open **Patches**, tap the pencil/edit button, then **+ → Enter URL**.
2. Add:

   ```text
   https://raw.githubusercontent.com/kroune/revanced-tiktok-patches/main/manager-source.json
   ```

3. Select this source when patching TikTok. To try versions not declared by upstream, enable **Settings → Advanced → Safeguards → Turn off version compatibility check**.

Verified target: **TikTok 48.1.3**. The maintained patch set includes Fix Google login, Settings, Playback speed, Sanitize sharing links, Feed filter, Downloads, SIM spoof, and Disable login requirement. SIM spoof defaults to `us`, `310160` (T-Mobile); its patch options can be changed before patching. For guest search, enable both **SIM spoof** and **Disable login requirement**.

For Google login on a re-signed TikTok, install [ReVanced GmsCore](https://github.com/ReVanced/GmsCore) (`app.revanced.android.gms`) and sign in to the same Google account there. The patch redirects only the Google sign-in flow to GmsCore when it is installed.

Manager needs a complete standalone APK, not an `.apkm`/`.apks` bundle or a split `base.apk`.

## Build and release

```bash
./gradlew :patches:buildAndroid
```

The bundle is written to `patches/build/libs/patches-<version>.rvp`.

To publish a release, run the **Release** GitHub Actions workflow with a new version. It builds and uploads the RVP, creates the GitHub release, and updates `manager-source.json` for Manager.

Upstream source and license remain covered by the included GPL license and changelog.
