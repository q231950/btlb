#!/bin/sh

# Fails when a Swift package uses `onTapGesture`. A view with a tap gesture has no button trait, no label
# and no selected state for VoiceOver, Voice Control and Switch Control, so use a `Button` instead
# (Documentation/Accessibility-plan.md, C3).
#
# A gesture that really isn't a button can stay when its line contains `lint: allow onTapGesture`
# with a reason, for example `.onTapGesture { ... } // lint: allow onTapGesture, dismisses the keyboard`.

repo_root="$(cd "$(dirname "$0")/.." && pwd)"

matches=$(grep -rn --include='*.swift' 'onTapGesture' "$repo_root"/Packages/*/Sources | grep -v 'lint: allow onTapGesture')

if [ -n "$matches" ]; then
    echo "error: onTapGesture in the packages, use a Button so the control is accessible:"
    echo "$matches"
    exit 1
fi

echo "No onTapGesture in the packages."
