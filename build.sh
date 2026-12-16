#!/bin/bash
set -eu
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
b="${BUILD_TOOLS:-$sdk/build-tools/35.0.0}"
a="${ANDROID_JAR:-$sdk/platforms/android-35/android.jar}"
dir=$(mktemp -d)
mkdir -p "$dir/classes" "$dir/generated"
python3 tone.py
"$b/aapt2" compile --dir res -o "$dir/res.zip"
"$b/aapt2" link -I "$a" --manifest AndroidManifest.xml --java "$dir/generated" -0 wav -o "$dir/app.apk" "$dir/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$a" -cp "$b/core-lambda-stubs.jar" -d "$dir/classes" src/*.java "$dir/generated/dev/wakecode/alarm/R.java"
jar cf "$dir/classes.jar" -C "$dir/classes" .
"$b/d8" --min-api 26 --lib "$a" --output "$dir" "$dir/classes.jar"
(cd "$dir" && zip -q -0 app.apk classes.dex)
"$b/zipalign" -f 4 "$dir/app.apk" "$dir/aligned.apk"
if [ ! -f signing.p12 ]; then
    umask 077
    openssl rand -hex 24 > signing.pass
    keytool -genkeypair -keystore signing.p12 -storepass:file signing.pass -alias wakecode -keyalg RSA -keysize 3072 -validity 10000 -dname CN=WakeCode
fi
"$b/apksigner" sign --ks signing.p12 --ks-pass file:signing.pass --out WakeCode.apk "$dir/aligned.apk"
chmod 644 WakeCode.apk
"$b/apksigner" verify --verbose WakeCode.apk
"$b/aapt2" dump badging WakeCode.apk | head -25
