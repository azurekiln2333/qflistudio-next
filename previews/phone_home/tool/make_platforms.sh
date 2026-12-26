#!/usr/bin/env bash
# Generate the platform folders on the runner. They are not kept in Git.
# Usage: bash tool/make_platforms.sh <android|ios>
set -euo pipefail
cd "$(dirname "$0")/.."
platform="$1"
# flutter create builds the id as <org>.<project name>, so generate with that
# name and keep our own pubspec, lib and test.
work="$(mktemp -d)"
flutter create --platforms="$platform" --org "$PREVIEW_ORG" \
  --project-name uipreview --no-pub "$work/uipreview"
cp -R "$work/uipreview/$platform" "$platform"

logo="../../web/icons/Icon-512.png"
case "$platform" in
  android)
    sed -i 's/android:label="uipreview"/android:label="QFLI 预览"/' \
      android/app/src/main/AndroidManifest.xml
    grep -q 'QFLI 预览' android/app/src/main/AndroidManifest.xml
    for dir in android/app/src/main/res/mipmap-*; do
      cp "$logo" "$dir/ic_launcher.png"
    done
    ;;
  ios)
    plist=ios/Runner/Info.plist
    /usr/libexec/PlistBuddy -c 'Set :CFBundleDisplayName QFLI 预览' "$plist"
    # 120 Hz 的 iPhone 不加这一项只跑 60。
    /usr/libexec/PlistBuddy -c 'Add :CADisableMinimumFrameDurationOnPhone bool true' "$plist" 2>/dev/null ||
      /usr/libexec/PlistBuddy -c 'Set :CADisableMinimumFrameDurationOnPhone true' "$plist"
    icons=ios/Runner/Assets.xcassets/AppIcon.appiconset
    for icon in "$icons"/*.png; do
      size="$(sips -g pixelWidth "$icon" | awk '/pixelWidth/ {print $2}')"
      sips -z "$size" "$size" "$logo" --out "$icon" > /dev/null
    done
    ;;
esac
flutter pub get
