#!/bin/sh

# Fails when an icon-only button or menu in a Swift package has an `accessibilityLabel` but no
# `accessibilityInputLabels`. Voice Control users say a button's name to tap it, and a long label like
# "Katalog für die Suche auswählen" is hard to say, so icon-only buttons get a short input label as well
# (Documentation/Accessibility-plan.md, C9; Documentation/Accessibility-UI-tests-plan.md, F9).
#
# A button counts as icon-only when its label (the `label:` closure, or the trailing closure of
# `Button(action:)`) has an `Image(systemName:` and no `Text(` or `Label(`. The `.accessibilityLabel` has to
# follow within 15 lines of the `label:` closure (or of the `Button`, without one), and the input labels in the
# same modifier chain. It's a line-based check, not a parser, so it can miss buttons written differently.
#
# A label that is short enough to say already, one word like "Lesezeichen", "Verfügbarkeit" or "Exportieren",
# can stay without input labels when its modifier chain contains `lint: allow no input labels` with a reason,
# for example `// lint: allow no input labels, one word: "Lesezeichen"`. So can a button that isn't an element
# of its own, because a parent ignores its children.

repo_root="$(cd "$(dirname "$0")/.." && pwd)"

matches=$(find "$repo_root"/Packages/*/Sources -name '*.swift' -print0 | xargs -0 awk '
    FNR == 1 {
        if (pending) print pending_location
        start = 0; label = 0; icon = 0; text = 0; pending = 0
    }

    # The modifier chain after the accessibilityLabel of an icon-only button: lines that start with "." or "//".
    pending {
        if ($0 ~ /accessibilityInputLabels|lint: allow no input labels/) {
            pending = 0
        } else if ($0 !~ /^[ \t]*(\.|\/\/)/) {
            print pending_location
            pending = 0
        }
    }

    /(^|[^A-Za-z])(Button|Menu)[ \t]*[({]/ { start = FNR; label = 0; icon = 0; text = 0 }

    start && /label:[ \t]*\{/ { label = FNR; icon = 0; text = 0 }

    start && /Image\(systemName:/ { icon = 1 }

    start && /(^|[^A-Za-z])(Text|Label)[ \t]*[({]/ && !/accessibilityLabel/ { text = 1 }

    start && /\.accessibilityLabel\(/ {
        if (icon && !text && FNR - (label ? label : start) <= 15) {
            if ($0 ~ /accessibilityInputLabels|lint: allow no input labels/) {
                pending = 0
            } else {
                pending = 1
                pending_location = FILENAME ":" FNR ":" $0
            }
        }
        start = 0
    }

    END { if (pending) print pending_location }
')

if [ -n "$matches" ]; then
    echo "error: icon-only buttons with an accessibilityLabel but no accessibilityInputLabels in the packages,"
    echo "add a short name to say with Voice Control, or 'lint: allow no input labels' with a reason:"
    echo "$matches"
    exit 1
fi

echo "Every icon-only button in the packages has input labels or an opt-out."
