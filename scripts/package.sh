#!/bin/sh
# Personal builds only. Reuse the same private local key for in-place upgrades.
set -eu
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-"$HOME/Library/Android/sdk"}
signer="$sdk/build-tools/${BUILD_TOOLS_VERSION:-36.1.0}/apksigner"
test -x "$signer" || { echo "Missing apksigner at $signer" >&2; exit 1; }
./gradlew check assembleRelease "$@"
keys="$HOME/.android/oneclip"
store="$keys/oneclip.p12"
password="$keys/password"
(
    umask 077
    mkdir -p "$keys"
    if [ ! -f "$store" ] && [ ! -f "$password" ]; then
        openssl rand -hex 32 > "$password"
        keytool -genkeypair -keystore "$store" -storetype PKCS12 \
            -storepass:file "$password" -alias oneclip -keyalg RSA -keysize 3072 \
            -validity 11000 -dname "CN=OneClip Local"
    fi
    test -s "$store" && test -s "$password" || {
        echo "Restore the existing signing files in $keys before packaging." >&2
        exit 1
    }
)
out=app/build/outputs/apk/release
"$signer" sign --ks "$store" --ks-pass "file:$password" --ks-key-alias oneclip \
    --out "$out/OneClip.apk" "$out/app-release-unsigned.apk"
"$signer" verify --verbose "$out/OneClip.apk"
shasum -a 256 "$out/OneClip.apk"
