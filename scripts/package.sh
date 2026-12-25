#!/bin/sh
# Build a signed release APK. Reuse the same private key, or updates will not install.
set -eu
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-"$HOME/Library/Android/sdk"}
tools="$sdk/build-tools/${BUILD_TOOLS_VERSION:-$(ls "$sdk/build-tools" | sort -V | tail -1)}"
test -x "$tools/apksigner" || { echo "Missing apksigner in $tools" >&2; exit 1; }
keys=${SIGNING_DIR:-"$HOME/.android/shorts-braker"}
store="$keys/shorts-braker.p12"
password="$keys/password"
(
    umask 077
    mkdir -p "$keys"
    if [ ! -f "$store" ] && [ ! -f "$password" ]; then
        openssl rand -hex 32 > "$password"
        keytool -genkeypair -keystore "$store" -storetype PKCS12 \
            -storepass:file "$password" -alias shorts-braker -keyalg RSA -keysize 3072 \
            -validity 11000 -dname "CN=Shorts Braker"
        echo "Created a new signing key in $keys. Back it up." >&2
    fi
    test -s "$store" && test -s "$password" || {
        echo "Restore the existing signing files in $keys before packaging." >&2
        exit 1
    }
)
./gradlew check assembleRelease "$@"
version=$(sed -n "s/.*versionName '\(.*\)'.*/\1/p" app/build.gradle)
apk="ShortsBraker-$version.apk"
mkdir -p dist
"$tools/apksigner" sign --ks "$store" --ks-pass "file:$password" \
    --out "dist/$apk" app/build/outputs/apk/release/app-release-unsigned.apk
rm -f "dist/$apk.idsig"
"$tools/apksigner" verify --verbose "dist/$apk"
(cd dist && shasum -a 256 "$apk" | tee "$apk.sha256")
