#!/usr/bin/env bash
# dist/ikimiz.apk'yı yalnızca JDK, Node+Playwright ve Python 3 ile üretir (Android SDK gerekmez).
# İmza anahtarı: KEYSTORE / KEYSTORE_PASS ortam değişkenleri ya da ikimiz/release.p12 (git'e girmez).
# Güncellemelerin eski sürümün üstüne kurulabilmesi için hep AYNI anahtar kullanılmalı.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
APP="$ROOT/ikimiz"
B="$ROOT/build/ikimiz"; T="$ROOT/build/tools"; mkdir -p "$T" "$B" "$ROOT/dist"
G=https://maven-central.storage-download.googleapis.com/maven2
fetch(){ [ -s "$T/$2" ] || curl -sfL -o "$T/$2" "$G/$1/$2"; }
fetch com/jakewharton/android/repackaged/dalvik-dx/16.0.1 dalvik-dx-16.0.1.jar
fetch com/android/tools/build/apksig/2.3.0 apksig-2.3.0.jar
fetch org/robolectric/android-all/14-robolectric-10818077 android-all-14-robolectric-10818077.jar
ANDROID_JAR="$T/android-all-14-robolectric-10818077.jar"

echo "> javac"
rm -rf "$B/classes"; mkdir -p "$B/classes"
javac -nowarn -Xlint:-options -d "$B/classes" --release 8 -cp "$ANDROID_JAR" $(find "$APP/src" -name '*.java')

echo "> dx"
java -cp "$T/dalvik-dx-16.0.1.jar" com.android.dx.command.Main --dex --min-sdk-version=26 --output="$B/classes.dex" "$B/classes"

echo "> images"
node "$APP/tools/make_images.js" "$B/img"

echo "> pack"
python3 "$APP/tools/pack_apk.py" "$B/classes.dex" "$APP/web" "$B/img" "$B/unsigned.apk"

echo "> sign"
KS="${KEYSTORE:-$APP/release.p12}"; PW="${KEYSTORE_PASS:-ikimiz-release}"
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storetype PKCS12 -storepass "$PW" -keypass "$PW" -alias ikimiz \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Ikimiz, O=Ikimiz, C=TR" >/dev/null 2>&1
mkdir -p "$B/signer"
javac -d "$B/signer" -cp "$T/apksig-2.3.0.jar" "$ROOT/tools/Signer.java"
java --add-exports java.base/sun.security.x509=ALL-UNNAMED --add-exports java.base/sun.security.pkcs=ALL-UNNAMED --add-exports java.base/sun.security.util=ALL-UNNAMED \
  -cp "$B/signer:$T/apksig-2.3.0.jar" Signer "$B/unsigned.apk" "$ROOT/dist/ikimiz.apk" "$KS" "$PW" ikimiz
ls -la "$ROOT/dist/ikimiz.apk"
