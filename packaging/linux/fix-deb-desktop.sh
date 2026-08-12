#!/usr/bin/env bash
#
# Patches a jpackage-built .deb (in place) to fix desktop integration jpackage doesn't
# handle on its own — see comments below for each fix. install.sh (the non-packaged
# install) doesn't need this: it builds the .desktop file and installs the icon itself.
#
# Must run under `fakeroot` so the repacked .deb keeps the original root:root ownership.
set -euo pipefail

if [ "$#" -ne 3 ]; then
  echo "usage: fix-deb-desktop.sh <path-to-deb> <package-name> <StartupWMClass-value>" >&2
  exit 1
fi

DEB="$1"
PKG="$2"
WMCLASS="$3"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

dpkg-deb -R "$DEB" "$WORK"

DESKTOP_FILE="$WORK/opt/$PKG/lib/$PKG-$PKG.desktop"
ICON_FILE="$WORK/opt/$PKG/lib/$PKG.png"
[ -f "$DESKTOP_FILE" ] || { echo "ERROR: $DESKTOP_FILE not found in $DEB" >&2; exit 1; }
[ -f "$ICON_FILE" ] || { echo "ERROR: $ICON_FILE not found in $DEB" >&2; exit 1; }

# jpackage's .desktop template has no StartupWMClass, so GNOME can't match the running
# window to the launcher and falls back to a generic "gear" icon in the dock instead of
# the app icon. The value must be the real content window's WM_CLASS, which AWT derives
# from the main class name (dots -> dashes), e.g. "org-dev-minoreader-MainKt" — NOT the
# launcher/package name. A jpackage build also creates several internal AWT helper windows
# sharing the app's window title, whose WM_CLASS *is* the launcher name; matching on one of
# those instead of the real content window's WM_CLASS is a very easy mistake (xprop/xwininfo
# filtered by window title alone can land on either one) and silently keeps the gear icon.
grep -q '^StartupWMClass=' "$DESKTOP_FILE" || printf 'StartupWMClass=%s\n' "$WMCLASS" >> "$DESKTOP_FILE"
sed -i "s/^Categories=.*/Categories=Network;News;/" "$DESKTOP_FILE"

# jpackage drops the icon at an app-private path (/opt/<pkg>/lib/<pkg>.png) that Icon=
# points at directly — fine for resolving the .desktop entry itself (search, pinning),
# but several GNOME/Ubuntu-Dock code paths resolve a *running* window's icon by looking
# up an icon named after WM_CLASS in the standard hicolor theme, not by reading Icon=.
# install.sh already installs the icon into hicolor for this reason; mirror that here so
# the running app also gets the right dock icon instead of the StartupWMClass match alone.
ICON_THEME_DIR="$WORK/usr/share/icons/hicolor/512x512/apps"
mkdir -p "$ICON_THEME_DIR"
cp "$ICON_FILE" "$ICON_THEME_DIR/$PKG.png"

# Refresh the icon cache on install/removal so the hicolor addition above actually takes
# effect without waiting for some other trigger to rebuild it.
sed -i '/xdg-desktop-menu install/a gtk-update-icon-cache -f -t /usr/share/icons/hicolor >/dev/null 2>\&1 || true' "$WORK/DEBIAN/postinst"
sed -i '0,/^exit 0$/s//gtk-update-icon-cache -f -t \/usr\/share\/icons\/hicolor >\/dev\/null 2>\&1 || true\nexit 0/' "$WORK/DEBIAN/postrm"

dpkg-deb -b "$WORK" "$DEB"
