#!/bin/sh

# Turns Reduce Motion and Reduce Transparency on or off in a simulator, for the "Reduce Motion + Transparency"
# configuration of BTLBAccessibilityUITests.xctestplan (Documentation/Accessibility-UI-tests-plan.md, "Settings matrix").
# Neither setting is a trait or a launch argument, so the tests can't set them. Run this before the test run, on the
# simulator the tests run on, and turn the settings off again afterwards, since they stay on for every app and test.
#
# Usage: ci_scripts/simulator_reduce_motion.sh on|off [device]
#   device: a simulator's UDID or name, `booted` (the default) for the booted one
#
# The tests of that configuration skip when the test runner doesn't see Reduce Motion on, so a run without this script
# reports them as skipped rather than passing with animations.
#
# *verify*: the keys of com.apple.Accessibility (ReduceMotionEnabled, EnhancedBackgroundContrastEnabled) are what the
# Settings app writes, but they aren't public API. If the tests still skip, check them in the simulator's Settings app.

case "$1" in
    on) value=YES ;;
    off) value=NO ;;
    *)
        echo "usage: $0 on|off [device]"
        exit 1
        ;;
esac

device="${2:-booted}"

xcrun simctl spawn "$device" defaults write com.apple.Accessibility ReduceMotionEnabled -bool "$value" || exit 1
xcrun simctl spawn "$device" defaults write com.apple.Accessibility EnhancedBackgroundContrastEnabled -bool "$value" || exit 1

echo "Reduce Motion and Reduce Transparency are $1 in the simulator $device."
