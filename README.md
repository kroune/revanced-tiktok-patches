# ReVanced TikTok patches

A public ReVanced patch bundle based on the [upstream patches](https://gitlab.com/revanced/revanced-patches), with TikTok fixes tested on recent app versions.

## Use in ReVanced Manager

1. Open **Patches**, tap the pencil/edit button, then **+ → Enter URL**.
2. Add:

   ```text
   https://raw.githubusercontent.com/kroune/revanced-tiktok-patches/main/manager-source.json
   ```

3. Select the patches ending in **(48.1.3)** from **Kroune TikTok Patches**, not the same-named built-in patches. To try versions not declared by upstream, enable **Settings → Advanced → Safeguards → Turn off version compatibility check**.

Verified target: **TikTok 48.1.3**. The maintained patch set includes Fix Google login, Settings, Playback speed, Sanitize sharing links, Feed filter, Downloads, SIM spoof, and Disable login requirement. SIM spoof defaults to `us`, `310160` (T-Mobile); its patch options can be changed before patching. For guest search, enable both **SIM spoof (48.1.3)** and **Disable login requirement (48.1.3)**.

For Google login on a re-signed TikTok, install [ReVanced GmsCore](https://github.com/ReVanced/GmsCore) (`app.revanced.android.gms`) and sign in to the same Google account there. The patch redirects only the Google sign-in flow to GmsCore when it is installed.

### Prepare the TikTok input

Manager needs a reduced-DEX standalone APK because its 512 MB heap cannot warm Patcher's string cache for TikTok's complete DEX set. Put all 20 original split APKs in one directory, with the base named `base.apk`. Merge the complete split set with [APKEditor](https://github.com/REAndroid/APKEditor), then reduce only the classes exposed to the initial patch scan:

```bash
curl -LO https://github.com/REAndroid/APKEditor/releases/download/V1.4.9/APKEditor-1.4.9.jar
java -jar APKEditor-1.4.9.jar m -i splits -o tiktok-standalone.apk \
  -clean-meta -extractNativeLibs true
javac -cp revanced-cli-all.jar tools/MakeManagerReadyApk.java
java -cp revanced-cli-all.jar:tools MakeManagerReadyApk \
  tiktok-standalone.apk tools/manager-visible-classes.txt tiktok-manager.apk
```

Merging only `split_df_a_dex.apk` is not enough for Manager installation: the original base also requires its ABI and density splits. Select `tiktok-manager.apk` through Manager's **Storage** source. Do not use APKMirror's directly merged full-DEX APK for this workflow: Manager warms its class/string cache before any patch can run, so the finalizer cannot prevent that input from causing an OOM. The internal **Manager reduced-DEX support** dependency rebuilds the complete installable APK in bounded-memory batches. The CLI can also patch the normal standalone APK directly; the reduced input is only needed to stay within Manager's heap limit. No custom Manager or separate patcher process is required.

## Build and release

```bash
./gradlew :patches:buildAndroid
```

The bundle is written to `patches/build/libs/patches-<version>.rvp`.

To publish a release, run the **Release** GitHub Actions workflow with a new version. It builds and uploads the RVP, creates the GitHub release, and updates `manager-source.json` for Manager.

Upstream source and license remain covered by the included GPL license and changelog.
