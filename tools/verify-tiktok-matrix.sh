#!/usr/bin/env bash
set -euo pipefail

if (( $# < 2 )); then
    echo "Usage: $0 <patches.rvp> <original.apk> [more.apk ...]" >&2
    exit 2
fi

RVP=$(realpath "$1")
shift
TOOLS_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
CLI_JAR=${CLI_JAR:-$(realpath "$TOOLS_DIR/../../artifacts/revanced-cli-all.jar")}
RESULT_DIR=${RESULT_DIR:-$TOOLS_DIR/build/tiktok-matrix}
JAVA_HEAP=${JAVA_HEAP:--Xmx3g}
KEEP_APKS=${KEEP_APKS:-0}
if [[ ! -f $CLI_JAR ]]; then
    echo "Set CLI_JAR to a ReVanced CLI 6 all-in-one jar" >&2
    exit 2
fi
mkdir -p "$RESULT_DIR"

PATCHES=(
    'Fix Google login (48.1.3)'
    'Settings (48.1.3)'
    'Playback speed (48.1.3)'
    'Sanitize sharing links (48.1.3)'
    'Feed filter (48.1.3)'
    'Downloads (48.1.3)'
    'SIM spoof (48.1.3)'
    'Disable login requirement (48.1.3)'
    'Show seekbar'
    'Remember clear display'
)
ENABLE_ARGS=()
for patch in "${PATCHES[@]}"; do
    ENABLE_ARGS+=(-e "$patch")
done

SIGN_ARGS=()
if [[ -n ${KEYSTORE:-} ]]; then
    SIGN_ARGS=(
        --keystore="$KEYSTORE"
        --keystore-password="${KEYSTORE_PASS:-tiktokdebug}"
        --keystore-entry-alias="${KEY_ALIAS:-tiktokdebug}"
        --keystore-entry-password="${KEYSTORE_PASS:-tiktokdebug}"
    )
fi

javac -cp "$CLI_JAR" "$TOOLS_DIR/VerifyPlaybackSpeedReferences.java"

for apk in "$@"; do
    apk=$(realpath "$apk")
    id=$(basename "$apk" .apk)
    out=$RESULT_DIR/$id-patched.apk
    work=$RESULT_DIR/$id-input.apk
    log=$RESULT_DIR/$id-patch.log
    rm -f "$out" "$work" "$log"
    originalHash=$(sha256sum "$apk" | cut -d' ' -f1)

    echo "=== $(aapt dump badging "$apk" | head -1)"
    # Some resource patches need a mutable input. Never modify the official history APK.
    cp --reflink=auto "$apk" "$work"
    java "$JAVA_HEAP" -jar "$CLI_JAR" patch "$work" \
        -p "$RVP" -b -f --exclusive "${ENABLE_ARGS[@]}" \
        "${SIGN_ARGS[@]}" --purge -o "$out" 2>&1 | tee "$log"
    rm -f "$work"
    test "$(sha256sum "$apk" | cut -d' ' -f1)" = "$originalHash"

    # CLI 6 can return zero after an individual patch exception.
    ! grep -q 'SEVERE:.*failed' "$log"
    for patch in "${PATCHES[@]}"; do
        grep -Fq "\"$patch\" succeeded" "$log"
    done

    java -Xmx2g -cp "$CLI_JAR:$TOOLS_DIR" VerifyPlaybackSpeedReferences "$out"
    apksigner verify "$out"
    unzip -tq "$out" >/dev/null

    manifest=$RESULT_DIR/$id-manifest.txt
    aapt2 dump xmltree --file AndroidManifest.xml "$out" > "$manifest"
    grep -q 'app.revanced.android.gms.SPOOFED_PACKAGE_NAME' "$manifest"
    grep -q 'app.revanced.android.gms.SPOOFED_PACKAGE_SIGNATURE' "$manifest"
    grep -q 'd79f7cb8509a5e7e71c4f2afcfb75ea8c87177ca' "$manifest"
    grep -q 'android:name(0x01010003)="app.revanced.android.gms"' "$manifest"
    sha256sum "$apk" "$out" > "$RESULT_DIR/$id.sha256"

    if [[ $KEEP_APKS == 1 ]]; then
        echo "Kept $out"
    else
        rm -f "$out"
    fi
    echo "PASS: $id"
done
