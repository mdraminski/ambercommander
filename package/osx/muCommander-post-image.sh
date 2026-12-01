#!/bin/sh
set -e
sed -i '' '5i\
  <key>NSSupportsAutomaticGraphicsSwitching<\/key>\
  <true\/>
' build/AmberCommander.app/Contents/Info.plist

/usr/bin/plutil -replace CFBundleShortVersionString -string "$1" build/AmberCommander.app/Contents/Info.plist
