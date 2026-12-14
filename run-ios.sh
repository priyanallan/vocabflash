#!/usr/bin/env bash
# Build the iOS host app and launch it on the iOS Simulator.
#
#   ./run-ios.sh                 # default simulator (iPhone 18 Pro)
#   ./run-ios.sh "iPhone 17"     # pick any installed simulator
#
# Requires macOS + Xcode. First run downloads the Gradle distribution and
# compiles the Kotlin/Native framework, so it is slow; later runs are cached.
set -euo pipefail
cd "$(dirname "$0")"

DEVICE="${1:-iPhone 18 Pro}"
BUNDLE_ID="com.priyanallan.vocabflash"
APP_PATH="iosApp/build/Build/Products/Debug-iphonesimulator/iosApp.app"

echo "==> Building iosApp for $DEVICE"
xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Debug \
  -sdk iphonesimulator \
  -destination "platform=iOS Simulator,name=$DEVICE" \
  -derivedDataPath iosApp/build \
  build

echo "==> Booting simulator: $DEVICE"
xcrun simctl boot "$DEVICE" 2>/dev/null || true
xcrun simctl bootstatus "$DEVICE" -b >/dev/null

# Open the simulator UI. Xcode <= 16 ships Simulator.app; Xcode 27+ replaced it
# with DeviceHub.app, so check both locations before giving up.
open_simulator_ui() {
  local dev
  dev="$(xcode-select -p)"
  for candidate in \
    "$dev/Applications/Simulator.app" \
    "$(dirname "$dev")/Applications/DeviceHub.app" \
    "/Applications/Xcode.app/Contents/Applications/DeviceHub.app"
  do
    if [ -d "$candidate" ]; then
      open "$candidate"
      return 0
    fi
  done
  open -a DeviceHub 2>/dev/null || open -a Simulator 2>/dev/null
}

if ! open_simulator_ui; then
  echo "    (no Simulator/DeviceHub UI found - the app is still running headlessly)"
  echo "    Inspect it with: xcrun simctl io \"$DEVICE\" screenshot /tmp/sim.png"
fi

echo "==> Installing and launching $BUNDLE_ID"
xcrun simctl install "$DEVICE" "$APP_PATH"
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" 2>/dev/null || true
xcrun simctl launch "$DEVICE" "$BUNDLE_ID"

echo "==> Done. The app is running in the Simulator (console: 'xcrun simctl launch --console-pty \"$DEVICE\" $BUNDLE_ID')."
