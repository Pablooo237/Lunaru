#!/usr/bin/env sh
#
# Build a signed release APK and publish it as a GitHub Release (used by the
# in-app updater). The release tag must be numeric and equal to the versionCode,
# so the app can detect the update.
#
# Usage:
#   ./scripts/release.sh <versionCode> <versionName> ["notas"]
#   RELEASES_REPO can override the default repo (Pablooo237/Lunaru).
#
# Requirements:
#   - Same keystore every release. Provide it in keystore.properties (recommended)
#     with keys storeFile/storePassword/keyAlias/keyPassword, or via KEYSTORE_PATH,
#     STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD environment variables.
#   - To publish automatically: GitHub CLI (`gh`) installed and authenticated.
#     If `gh` is missing, the script builds the APK and prints the steps to
#     publish it manually from the web.
#
set -eu

# Gradle/AGP needs a full JDK (javac), not a JRE. Some systems leave JAVA_HOME
# pointing at a JRE (e.g. /usr/lib/jvm/java-25-openjdk), which fails with
# "does not provide the required capabilities: [JAVA_COMPILER]". Pick a JDK
# automatically when JAVA_HOME is unset or lacks javac.
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/javac" ]; then
  for candidate in \
    "$HOME/.jdks/jbr-21.0.11" \
    "$HOME/.jdks"/* \
    "/usr/lib/jvm/java-21-openjdk-amd64" \
    "/usr/lib/jvm/java-21-openjdk" \
    "/usr/lib/jvm/java-17-openjdk-amd64" \
    "/usr/lib/jvm/java-17-openjdk"; do
    if [ -x "$candidate/bin/javac" ]; then
      JAVA_HOME="$candidate"
      export JAVA_HOME
      break
    fi
  done
fi
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/javac" ]; then
  echo "ERROR: no se encontró un JDK con javac (se requiere JDK 17 o 21)."
  echo "Definí JAVA_HOME apuntando a un JDK, por ejemplo:"
  echo "  export JAVA_HOME=\"\$HOME/.jdks/jbr-21.0.11\""
  exit 1
fi
echo ">> JAVA_HOME=$JAVA_HOME"

VERSION_CODE="${1:-}"
VERSION_NAME="${2:-}"
NOTES="${3:-Actualización de la aplicación}"
RELEASES_REPO="${RELEASES_REPO:-Pablooo237/Lunaru}"

if [ -z "$VERSION_CODE" ] || [ -z "$VERSION_NAME" ]; then
  echo "Uso: ./scripts/release.sh <versionCode> <versionName> [\"notas\"]"
  exit 1
fi

if [ -z "$RELEASES_REPO" ]; then
  echo "ERROR: RELEASES_REPO está vacío (repo público donde se hospeda el APK)."
  exit 1
fi

APK="app/build/outputs/apk/release/app-release.apk"
TAG="$VERSION_CODE"

echo ">> Compilando versión $VERSION_NAME ($VERSION_CODE) firmada…"
./gradlew -Dorg.gradle.java.home="$JAVA_HOME" :app:clean :app:assembleRelease \
  -PversionCode="$VERSION_CODE" \
  -PversionName="$VERSION_NAME"

if [ ! -f "$APK" ]; then
  echo "ERROR: no se generó el APK firmado en $APK"
  echo "Verifica que exista la keystore y las variables KEYSTORE_PATH/STORE_PASSWORD/KEY_PASSWORD."
  exit 1
fi

# Verify the freshly built APK actually carries the requested version. This
# prevents publishing a stale or incorrectly-versioned APK (e.g. one left over
# in app/release/ by Android Studio's "Generate Signed APK").
META="app/build/outputs/apk/release/output-metadata.json"
BUILT_CODE=""
BUILT_NAME=""
if [ -f "$META" ]; then
  BUILT_CODE=$(grep -o '"versionCode": [0-9]*' "$META" | head -1 | grep -o '[0-9]*')
  BUILT_NAME=$(grep -o '"versionName": "[^"]*"' "$META" | head -1 | sed -e 's/.*"versionName": "//' -e 's/"$//')
fi
if [ "$BUILT_CODE" != "$VERSION_CODE" ] || [ "$BUILT_NAME" != "$VERSION_NAME" ]; then
  echo "ERROR: el APK generado NO tiene la versión esperada. No se publica nada."
  echo "  esperado: versionCode=$VERSION_CODE  versionName=$VERSION_NAME"
  echo "  obtenido: versionCode=${BUILT_CODE:-?}  versionName=${BUILT_NAME:-?}"
  echo "Revisa app/build.gradle.kts y que el build aplique -PversionCode/-PversionName."
  exit 1
fi
echo ">> APK verificado: versionCode=$BUILT_CODE  versionName=$BUILT_NAME"
APK_ABS="$(cd "$(dirname "$APK")" && pwd)/$(basename "$APK")"
echo ">> APK: $APK_ABS"

if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  echo ">> Creando release '$TAG' en $RELEASES_REPO…"
  gh release create "$TAG" "$APK" \
    --repo "$RELEASES_REPO" \
    --title "v$VERSION_NAME ($VERSION_CODE)" \
    --notes "$NOTES"
  echo ">> Listo. Los dispositivos verán la actualización al abrir la app."
  exit 0
fi

echo ""
echo "======================================================================"
echo " APK firmado generado (falta publicarlo; 'gh' no está disponible)."
echo "======================================================================"
echo "1) Abre:  https://github.com/$RELEASES_REPO/releases/new"
echo "2) Tag:    $TAG      (numérico, igual al versionCode; créalo)"
echo "3) Título: v$VERSION_NAME ($VERSION_CODE)"
echo "4) Adjunta este archivo como asset:"
echo "          $APK_ABS"
echo "5) Publica el release."
echo ""
echo "El tag DEBE ser exactamente '$TAG' y el asset un '.apk', o el updater"
echo "no detectará la actualización."
