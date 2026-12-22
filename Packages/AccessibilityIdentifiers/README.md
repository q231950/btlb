# AccessibilityIdentifiers

The accessibility identifiers of BTLB in one enum, `AccessibilityIdentifier`, which the app, its feature packages and the
UI tests (`BTLBUITests`) share. Identifiers are dotted and lowercase, from the tab or area down to the element, for example
`accounts.list.item`. Rows that repeat get a suffix from a function, for example
`AccessibilityIdentifier.Accounts.loanRow(barcode:)` gives `accounts.loan.row.DEMO-0001`.

`UITestLaunch` has the launch environment keys and seeds of the app's `DEBUG`-only UI test hooks (`UITestHooks.swift`),
and the made-up data of its stubs (search, sign-in, AI recommender), so the app and the UI tests use the same strings.

The package has no dependencies, so the UI test bundle can link it without linking app code. See
`Documentation/Accessibility-UI-tests-plan.md`, F1.
