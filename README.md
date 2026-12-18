# ReVanced TikTok patches

A public ReVanced patch bundle based on the [upstream patches](https://gitlab.com/revanced/revanced-patches), with TikTok fixes tested on recent app versions.

## Use in ReVanced Manager

1. Open **Patches**, tap the pencil/edit button, then **+ → Enter URL**.
2. Add:

   ```text
   https://raw.githubusercontent.com/kroune/revanced-tiktok-patches/main/manager-source.json
   ```

3. Select the patches ending in **(48.1.3)** from **Kroune TikTok Patches**, not the same-named built-in patches. To try versions not declared by upstream, enable **Settings → Advanced → Safeguards → Turn off version compatibility check**.

Primary runtime-tested target: **TikTok 48.1.3**. The static patch matrix also passes on **48.0.4, 48.2.1, and 48.2.3** with all ten patches, DEX reference checks, manifest checks, and APK signature verification. The maintained patch set includes Fix Google login, Settings, Playback speed, Sanitize sharing links, Feed filter, Downloads, SIM spoof, and Disable login requirement. SIM spoof defaults to `us`, `310160` (T-Mobile); its patch options can be changed before patching. For guest search, enable both **SIM spoof (48.1.3)** and **Disable login requirement (48.1.3)**.

For Google login on a re-signed TikTok, install [ReVanced GmsCore](https://github.com/ReVanced/GmsCore) (`app.revanced.android.gms`) and sign in to the same Google account there. The patch redirects only the Google sign-in flow to GmsCore when it is installed.

### Prepare the TikTok input

Manager's default 512 MB heap cannot warm Patcher's string cache for TikTok's complete DEX set. You can either use the built-in separate patcher process with a larger heap as described below, or prepare a reduced-DEX standalone APK. For the reduced option, put all 20 original split APKs in one directory, with the base named `base.apk`. Merge the complete split set with [APKEditor](https://github.com/REAndroid/APKEditor), then reduce only the classes exposed to the initial patch scan:

```bash
curl -LO https://github.com/REAndroid/APKEditor/releases/download/V1.4.9/APKEditor-1.4.9.jar
java -jar APKEditor-1.4.9.jar m -i splits -o tiktok-standalone.apk \
  -clean-meta -extractNativeLibs true
javac -cp revanced-cli-all.jar tools/MakeManagerReadyApk.java
java -cp revanced-cli-all.jar:tools MakeManagerReadyApk \
  tiktok-standalone.apk tools/manager-visible-classes.txt tiktok-manager.apk
```

Merging only `split_df_a_dex.apk` is not enough for Manager installation: the original base also requires its ABI and density splits. For a full-DEX standalone APK, including APKMirror's merged output, enable **Settings → Advanced → Run Patcher in another process** and set its memory limit to **1024 MiB**; this avoids the initial class/string-cache OOM without preparing a special input. Alternatively, select the reduced `tiktok-manager.apk` through Manager's **Storage** source and use the default in-process runtime. The internal **Manager reduced-DEX support** dependency rebuilds the complete installable APK in bounded-memory batches. The CLI can also patch the normal standalone APK directly; the reduced input is only needed to stay within Manager's default 512 MB heap. No custom Manager is required.

## Build and release

```bash
./gradlew :patches:buildAndroid
```

The bundle is written to `patches/build/libs/patches-<version>.rvp`.

### Verify against APK history

Run all ten TikTok patches and validate the patched APKs, including playback-speed reference resolution:

```bash
CLI_JAR=/path/to/revanced-cli-all.jar \
  tools/verify-tiktok-matrix.sh patches/build/libs/patches-<version>.rvp \
  /path/to/tiktok-48.0.4.apk /path/to/tiktok-48.1.3.apk \
  /path/to/tiktok-48.2.1.apk /path/to/tiktok-48.2.3.apk
```

Logs and hashes are written to `tools/build/tiktok-matrix/`. The script patches disposable input copies and verifies that the history APKs stay unchanged. Patched APKs are deleted after verification; set `KEEP_APKS=1` to retain them. Set `KEYSTORE`, `KEYSTORE_PASS`, and `KEY_ALIAS` when a specific signing key is required.

To publish a release, run the **Release** GitHub Actions workflow with a new version. It builds and uploads the RVP, creates the GitHub release, and updates `manager-source.json` for Manager.

Upstream source and license remain covered by the included GPL license and changelog.
