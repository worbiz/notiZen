#!/usr/bin/env bash
#
# Baut die eigenständigen Linux-Artefakte aus dem Gradle-Distributable:
#   notizen-<version>-linux.tar.gz
#   notizen-<version>-linux.run
#   notizen_<version>_amd64.deb
#   SHA256SUMS
#
# Optional wird eine AppImage gebaut, wenn appimagetool verfügbar ist.
#
# Voraussetzung:
#   ./gradlew :desktopApp:createDistributable
#
# Verwendung:
#   scripts/package-linux.sh
#   VERSION=0.2.0 scripts/package-linux.sh
#   APPIMAGETOOL=/pfad/zu/appimagetool scripts/package-linux.sh
#
set -euo pipefail

ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
VERSION=${VERSION:-0.1.0}
ARCH=${ARCH:-amd64}
APP_NAME="notiZen"
APP_DIR=${APP_DIR:-"$ROOT/desktopApp/build/compose/binaries/main/app/$APP_NAME"}
OUT_DIR=${OUT_DIR:-"$ROOT/dist/linux"}
SOURCE_DATE_EPOCH=${SOURCE_DATE_EPOCH:-}

if [ ! -x "$APP_DIR/bin/notiZen" ]; then
    echo "Fehler: $APP_DIR/bin/notiZen fehlt." >&2
    echo "Zuerst bauen: ./gradlew :desktopApp:createDistributable" >&2
    exit 1
fi

mkdir -p "$OUT_DIR"
WORK=$(mktemp -d "${TMPDIR:-/tmp}/notizen-package.XXXXXX")
trap 'rm -rf "$WORK"' EXIT

TARBALL="$OUT_DIR/notizen-$VERSION-linux.tar.gz"
RUNFILE="$OUT_DIR/notizen-$VERSION-linux.run"
DEB="$OUT_DIR/notizen_${VERSION}_${ARCH}.deb"
APPIMAGE="$OUT_DIR/notizen-$VERSION-x86_64.AppImage"

tar_common=()
if [ -n "$SOURCE_DATE_EPOCH" ]; then
    tar_common+=("--mtime=@$SOURCE_DATE_EPOCH")
fi

echo "[1/4] tar.gz bauen"
STAGE="$WORK/stage"
mkdir -p "$STAGE"
cp -a "$APP_DIR" "$STAGE/$APP_NAME"
cp "$ROOT/LICENSE" "$STAGE/$APP_NAME/LICENSE"
tar -C "$STAGE" -czf "$TARBALL" "$APP_NAME"
gzip -t "$TARBALL"

echo "[2/4] selbstextrahierendes .run bauen"
RUN_HEADER="$WORK/run-header.sh"
cat > "$RUN_HEADER" <<'RUN_HEADER_EOF'
#!/bin/sh
set -eu
INSTALL_DIR="${NOTIZEN_INSTALL_DIR:-$HOME/.local/share/notiZen}"
BIN_DIR="${NOTIZEN_BIN_DIR:-$HOME/.local/bin}"
DATA_HOME="${XDG_DATA_HOME:-$HOME/.local/share}"
APPS_DIR="$DATA_HOME/applications"
ICON_DIR="$DATA_HOME/icons/hicolor/1024x1024/apps"

mkdir -p "$INSTALL_DIR" "$BIN_DIR" "$APPS_DIR" "$ICON_DIR"
ARCHIVE_START=$(awk '/^__ARCHIVE_BELOW__/ { print NR + 1; exit 0 }' "$0")
tail -n +"$ARCHIVE_START" "$0" | tar -xzf - -C "$INSTALL_DIR"
ln -sfn "$INSTALL_DIR/notiZen/bin/notiZen" "$BIN_DIR/notizen"
cp -f "$INSTALL_DIR/notiZen/lib/notiZen.png" "$ICON_DIR/notizen.png"

cat > "$APPS_DIR/notizen.desktop" <<DESKTOP_EOF
[Desktop Entry]
Type=Application
Name=notiZen
GenericName=Notizen und OpenPGP
Comment=Lokale Notizen, OpenPGP und sichere Dateiverarbeitung
Exec="$BIN_DIR/notizen"
Icon=notizen
Terminal=false
Categories=Utility;Security;
Keywords=notes;notizen;pgp;verschlüsselung;
StartupNotify=true
DESKTOP_EOF
chmod 644 "$APPS_DIR/notizen.desktop" "$ICON_DIR/notizen.png"

if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database -q "$APPS_DIR" 2>/dev/null || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -q -t -f "$DATA_HOME/icons/hicolor" 2>/dev/null || true
fi

echo "notiZen installiert unter $INSTALL_DIR"
echo "Launcher: $BIN_DIR/notizen"
exit 0
__ARCHIVE_BELOW__
RUN_HEADER_EOF

cat "$RUN_HEADER" "$TARBALL" > "$RUNFILE"
chmod 755 "$RUNFILE"

echo "[3/4] .deb bauen"
DEB_ROOT="$WORK/deb"
DATA_DIR="$DEB_ROOT/data"
CONTROL_DIR="$DEB_ROOT/control"
mkdir -p \
    "$DATA_DIR/opt" \
    "$DATA_DIR/usr/bin" \
    "$DATA_DIR/usr/share/applications" \
    "$DATA_DIR/usr/share/icons/hicolor/1024x1024/apps" \
    "$DATA_DIR/usr/share/metainfo" \
    "$DATA_DIR/usr/share/pixmaps" \
    "$DATA_DIR/usr/share/doc/notizen" \
    "$CONTROL_DIR"

cp -a "$APP_DIR" "$DATA_DIR/opt/$APP_NAME"
ln -s "/opt/$APP_NAME/bin/notiZen" "$DATA_DIR/usr/bin/notizen"
cp "$APP_DIR/lib/notiZen.png" "$DATA_DIR/usr/share/icons/hicolor/1024x1024/apps/notizen.png"
cp "$APP_DIR/lib/notiZen.png" "$DATA_DIR/usr/share/pixmaps/notizen.png"
cp "$ROOT/LICENSE" "$DATA_DIR/usr/share/doc/notizen/copyright"

cat > "$DATA_DIR/usr/share/applications/notizen.desktop" <<'DESKTOP_EOF'
[Desktop Entry]
Type=Application
Name=notiZen
GenericName=Notizen und OpenPGP
Comment=Lokale Notizen, OpenPGP und sichere Dateiverarbeitung
Exec=/usr/bin/notizen
Icon=notizen
Terminal=false
Categories=Utility;Security;
Keywords=notes;notizen;pgp;verschlüsselung;
StartupNotify=true
DESKTOP_EOF

cat > "$DATA_DIR/usr/share/metainfo/de.notizen.app.metainfo.xml" <<'APPSTREAM_EOF'
<?xml version="1.0" encoding="UTF-8"?>
<component type="desktop-application">
  <id>de.notizen.app</id>
  <name>notiZen</name>
  <summary>Lokale Notizen, OpenPGP und sichere Dateiverarbeitung</summary>
  <metadata_license>CC0-1.0</metadata_license>
  <project_license>MIT</project_license>
  <description>
    <p>notiZen speichert Notizen, OpenPGP-Schlüssel und Dateien ausschließlich lokal. Es gibt kein Konto, keine Cloud, keine Telemetrie und auf Android keine Netzwerkberechtigung.</p>
    <p>Die Anwendung unterstützt verschlüsselte Notizen, OpenPGP-Text- und Dateioperationen sowie Exporte nach TXT, PDF, DOCX, DOCM und ODT.</p>
  </description>
  <launchable type="desktop-id">notizen.desktop</launchable>
  <categories>
    <category>Utility</category>
    <category>Security</category>
  </categories>
  <keywords>
    <keyword>Notizen</keyword>
    <keyword>OpenPGP</keyword>
    <keyword>Verschlüsselung</keyword>
  </keywords>
</component>
APPSTREAM_EOF

chmod 644 \
    "$DATA_DIR/usr/share/applications/notizen.desktop" \
    "$DATA_DIR/usr/share/icons/hicolor/1024x1024/apps/notizen.png" \
    "$DATA_DIR/usr/share/metainfo/de.notizen.app.metainfo.xml" \
    "$DATA_DIR/usr/share/pixmaps/notizen.png" \
    "$DATA_DIR/usr/share/doc/notizen/copyright"

cat > "$CONTROL_DIR/postinst" <<'POSTINST_EOF'
#!/bin/sh
set -e
if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database -q /usr/share/applications 2>/dev/null || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor 2>/dev/null || true
fi
exit 0
POSTINST_EOF
cat > "$CONTROL_DIR/postrm" <<'POSTRM_EOF'
#!/bin/sh
set -e
if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database -q /usr/share/applications 2>/dev/null || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor 2>/dev/null || true
fi
exit 0
POSTRM_EOF
chmod 755 "$CONTROL_DIR/postinst" "$CONTROL_DIR/postrm"

INSTALLED_SIZE=$(du -sk "$DATA_DIR" | cut -f1)
cat > "$CONTROL_DIR/control" <<CONTROL_EOF
Package: notizen
Version: $VERSION
Section: utils
Priority: optional
Architecture: $ARCH
Maintainer: notiZen contributors
Installed-Size: $INSTALLED_SIZE
Description: Lokale Notizen, OpenPGP und sichere Dateiverarbeitung
 notiZen ist eine lokale, kontofreie Anwendung für verschlüsselte Notizen,
 OpenPGP-Schlüssel, Text- und Dateikryptographie sowie sichere Exporte.
CONTROL_EOF
chmod 644 "$CONTROL_DIR/control"

printf '2.0\n' > "$DEB_ROOT/debian-binary"
tar -C "$CONTROL_DIR" "${tar_common[@]}" --sort=name --owner=0 --group=0 --numeric-owner -cJf "$DEB_ROOT/control.tar.xz" .
tar -C "$DATA_DIR" "${tar_common[@]}" --sort=name --owner=0 --group=0 --numeric-owner -cJf "$DEB_ROOT/data.tar.xz" .
( cd "$DEB_ROOT" && ar rcsD "$DEB" debian-binary control.tar.xz data.tar.xz )

echo "[4/4] Prüfsummen erzeugen"
(
    cd "$OUT_DIR"
    sha256sum \
        "$(basename "$TARBALL")" \
        "$(basename "$RUNFILE")" \
        "$(basename "$DEB")" > SHA256SUMS
)

if [ -n "${APPIMAGETOOL:-}" ] || command -v appimagetool >/dev/null 2>&1; then
    TOOL=${APPIMAGETOOL:-appimagetool}
    echo "[optional] AppImage bauen"
    APPDIR="$WORK/AppDir"
    mkdir -p "$APPDIR/usr/bin" "$APPDIR/usr/lib"
    cp -a "$APP_DIR" "$APPDIR/usr/lib/notiZen"
    ln -s "../lib/notiZen/bin/notiZen" "$APPDIR/usr/bin/notizen"
    cp "$APP_DIR/lib/notiZen.png" "$APPDIR/notizen.png"
    ln -s notizen.png "$APPDIR/.DirIcon"

    cat > "$APPDIR/notizen.desktop" <<'APPIMAGE_DESKTOP_EOF'
[Desktop Entry]
Type=Application
Name=notiZen
GenericName=Notizen und OpenPGP
Comment=Lokale Notizen, OpenPGP und sichere Dateiverarbeitung
Exec=notizen
Icon=notizen
Terminal=false
Categories=Utility;Security;
Keywords=notes;notizen;pgp;verschlüsselung;
StartupNotify=true
APPIMAGE_DESKTOP_EOF

    mkdir -p "$APPDIR/usr/share/applications" "$APPDIR/usr/share/metainfo"
    cp "$APPDIR/notizen.desktop" "$APPDIR/usr/share/applications/notizen.desktop"
    cp "$DATA_DIR/usr/share/metainfo/de.notizen.app.metainfo.xml" "$APPDIR/usr/share/metainfo/"

    cat > "$APPDIR/AppRun" <<'APPRUN_EOF'
#!/bin/sh
set -eu
HERE=$(dirname "$(readlink -f "$0")")
exec "$HERE/usr/lib/notiZen/bin/notiZen" "$@"
APPRUN_EOF
    chmod 755 "$APPDIR/AppRun"

    ARCH=x86_64 "$TOOL" --no-appstream "$APPDIR" "$APPIMAGE"
    ( cd "$OUT_DIR" && sha256sum "$(basename "$APPIMAGE")" >> SHA256SUMS )
fi

echo
echo "Fertig: $OUT_DIR"
ls -lh "$OUT_DIR"
