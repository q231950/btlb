# Plan: Accessibility improvements

Status: plan only, nothing implemented. Nothing here was built or run: there is no Xcode, simulator or device on the planning machine, so every finding comes from reading the code. Items marked *verify* need a check with VoiceOver or Accessibility Inspector before they are fixed.

## Summary

BTLB is mostly standard SwiftUI (`List`, `NavigationStack`, `Toolbar`, `Button`, system fonts), so a lot works without extra effort: text scales with Dynamic Type, most rows are real `Button`s or `NavigationLink`s, and the tab bar, alerts, confirmation dialogs and sheets are system controls. Accessibility work so far is limited to about a dozen modifiers (see "Already done well").

The main gaps, in order of how much they hurt:

1. **Async results are silent.** Pull-to-refresh, renewal, account activation, deleting an account or bookmark, a search and the AI recommender all finish without anything VoiceOver says. A sighted person sees the list change, the icon turn green or red, or a spinner disappear. A VoiceOver user gets nothing, or only a haptic.
2. **Icon-only buttons and images without labels.** Search result bookmark and availability buttons, the AI recommender (sparkles) and info buttons, the App Store review button, the search history delete button, the avatar edit button, and every account avatar. VoiceOver reads SF Symbol names or the asset name (for example "avatar-tiger").
3. **State shown only visually.** A failed renewal only turns the icon red (the label falls back to "renew"). Selected avatar, selected library and selected bookmarks for the recommender are shown by a stroke, an icon or a checkmark, with no `.isSelected` trait. The bookmark buttons swap their label instead of being a toggle.
4. **Loans show a date but no due status.** Rows and detail say "December 3, 2026" and nothing like "due tomorrow" or "overdue". This affects everyone, but for VoiceOver users it is the main thing they come for.
5. **Dynamic Type breaks in a few fixed layouts.** The sign-in failure and error sheets and the AI info sheet are a `VStack` without a `ScrollView`, so text is cut off at accessibility sizes. Two-column `HStack` rows (charges, search history, inactive account) squeeze.
6. **The notification threshold slider speaks a percentage.** `DescriptiveSlider` binds a 0...1 value, so VoiceOver says "40 %" instead of "3 days". Adjusting it with VoiceOver may not save at all (*verify*).
7. **No Reduce Motion handling.** The two endless animations (renew button spinner, refreshing screen bounce) ignore the setting.
8. **No accessibility tests.** UI tests find elements by their German labels, and they aren't in any test plan.

## Deployment target and API choice

- All app targets (app, widget, notification service, tests) build for **iOS 26.0** (`BTLB.xcodeproj/project.pbxproj`, all 12 `IPHONEOS_DEPLOYMENT_TARGET` entries).
- The Swift packages declare lower minimums: `.iOS(.v16)` for `LibraryUI`, `LibraryCore`, `Charges`, `Libraries`, `BTLBSettings`, `BTLBIntents`, `Utilities`, `Persistence`, `Mocks`, `.iOS(.v17)` for `Accounts`, `Loans`, `Bookmarks`, `More`, and `.iOS("18.0")` for `Search`.
- So the app can use the SwiftUI accessibility APIs from iOS 17: `AccessibilityNotification.Announcement`, `.ScreenChanged`, `.LayoutChanged`, `accessibilitySpeechAnnouncementPriority` on `AttributedString`, `.accessibilityAddTraits(.isToggle)`, and `XCUIApplication.performAccessibilityAudit()` in UI tests.
- In the iOS 16 packages these APIs need `if #available(iOS 17, *)`. Simpler: raise the packages that get accessibility code (`LibraryUI` at least) to `.iOS(.v17)`, since the app requires 26 anyway. That is a one-line change per `Package.swift`, best done in a separate commit (Phase 0).
- Don't use `UIAccessibility.post(notification: .announcement, ...)` in new code. It has no priority, and the SwiftUI type does the same thing.

## Already done well

- Icon-only buttons with a localized label: add account (`Packages/Accounts/Sources/Accounts/Section/AccountsSectionView.swift:58`), delete account (`.../EditAccount/AccountEditView.swift:103`), delete bookmark (`Packages/Bookmarks/Sources/Bookmarks/BookmarkDetailView.swift:65`), select search catalogue (`Packages/Search/Sources/Search/Views/SearchSectionView.swift:111`), loan bookmark and renew buttons with a label that follows the state (`Packages/Loans/Sources/Loans/Loan/LoanDetailView.swift:88-102`, `:132-148`, `:182-190`). The renew labels are translated into all six languages (`Packages/Localization/Sources/Localization/Resources/*/Loans.strings`).
- The decorative chevron in the account header is hidden (`Packages/Accounts/Sources/Accounts/Section/AccountHeaderLink.swift:31`).
- The "Charges" label in an account section has the header trait (`Packages/Charges/Sources/Charges/AccountChargesRows.swift:72`).
- Loans, bookmarks, search results, libraries, recommendations and More entries are real `Button`s or `NavigationLink`s, so they get the button trait and their contents are read as one element.
- Availability rows say the status in words ("Library 1: available"), not only by icon or colour (`Packages/Search/Sources/Search/Search Result/AvailabilityItemView.swift:84-86`).
- The search field has a prompt naming the library (`SearchSectionView.swift:52-53`).
- The App Intent snippet views size their icons with `@ScaledMetric` (`Packages/BTLBIntents/Sources/BTLBIntents/RenewIntentSuccessView.swift:13`).
- Destructive actions ask first, in system confirmation dialogs, which VoiceOver handles well.
- Primary `RoundedButton` is white on black (`Packages/LibraryUI/Sources/LibraryUI/Resources/Colors.xcassets/buttonFill`, `primaryButtonForeground`), which has high contrast.
- Materials (`.thinMaterial` in `AvatarView` and `OpenSourceSectionView`) and the iOS 26 tab bar adapt to Reduce Transparency without extra code.
- There are no swipe actions, charts or Live Activities, so there is nothing to retrofit there.

## Findings by tab

The app's tabs are set up in `BTLBApp.swift:168-200`: **Accounts** (value 1, loans and charges of every account), **Bookmarks** (3), **More** (4) and **Search** (5, `role: .search`). The tab items are system `Tab`s with a title and symbol, so they need no work.

Priorities: **High** blocks or misleads a VoiceOver, Voice Control or large-text user on a core task. **Medium** makes a task slower or noisier. **Low** is polish.

### Accounts tab

List: `Packages/Accounts/Sources/Accounts/Section/AccountsSectionView.swift`, sections `AccountOverviewSection.swift`, rows `Packages/Loans/Sources/Loans/List/AccountLoansRows.swift`, `LoanItemView.swift`, `Packages/Charges/Sources/Charges/AccountChargesRows.swift`, shared `Packages/LibraryUI/Sources/LibraryUI/ItemView.swift`.

High

- **A1. No due status on loans.** ✅ `LoanItemView.swift:28` passes only `dueDate.formatted(date: .long, time: .omitted)`. Neither sighted nor VoiceOver users learn "overdue" or "due in 2 days" without doing the arithmetic. Add a status text (for example "Due tomorrow", "Overdue by 3 days", "Due in 12 days") that is shown and read. If colour is added for due soon or overdue later, it must come with that text or an icon, so it isn't colour alone (Differentiate Without Color). The relative text already exists in some form for notifications (`Packages/Loans/Sources/Loans/Loan/LoanViewModel.swift:53-68`) and the widget (`Localization.daysText`).
- **A2. Avatar images are read by asset name.** ✅ `Packages/LibraryUI/Sources/LibraryUI/AvatarView.swift:66` uses `Image(avatar.imageName, bundle: .module)` without a label, so VoiceOver says "avatar-tiger" in every account header (`AccountOverviewSection.swift:54`). In the header the avatar is decoration: use `Image(decorative:bundle:)` or `.accessibilityHidden(true)` there. Where it is chosen (avatar selection) give it a label from the localized animal names that already exist (`Packages/Accounts/Sources/Accounts/CreateAccount/AccountTemplateGenerator.swift:27-41`).
- **A3. Silent pull-to-refresh** ✅ (see "Announcements", R1). `AccountsSectionView.swift:116-118`, `AccountsSectionViewModel.swift:31-42`.

Medium

- **A4. Inline symbol in subtitles is read.** ✅ `ItemView.swift:54-63` builds `Text(Image(systemName:)) + Text(...)`, so every loan row reads "calendar, December 3" and every header "building columns, Bücherhallen Hamburg". Hide the symbol for accessibility (render it as a separate `Image` with `.accessibilityHidden(true)`) or give the subtitle a meaningful label ("Due December 3").
- **A5. Account headers aren't headings.** ✅ The header is a `NavigationLink` (`AccountHeaderLink.swift:24`) inside a `Section` header. Add `.accessibilityAddTraits(.isHeader)` to the link so the VoiceOver headings rotor jumps from account to account. Also add a hint ("Opens account settings") because it isn't obvious that a section header can be tapped.
- **A6. Item count string.** ✅ `AccountOverviewSection.swift:60-65` builds "(3 items)" from two keys with parentheses. VoiceOver reads the parentheses context awkwardly, and the singular/plural switch is wrong for Ukrainian (few/many). Use one string catalog key with plural variations and no parentheses in the spoken label.
- **A7. Charge rows read as two elements.** ✅ `AccountChargesRows.swift:76-93`: reason and amount are separate stops. Add `.accessibilityElement(children: .combine)` per row and to the sum row (`:98-105`). At accessibility text sizes the `HStack` with `Spacer` squeezes the reason; switch to a `VStack` when `dynamicTypeSize.isAccessibilitySize` (or `ViewThatFits`).
- **A8. Inactive account row.** ✅ `Packages/LibraryUI/Sources/LibraryUI/InactiveAccountView.swift:39-53`: text and "Activate" button side by side squeeze at large sizes (stack them vertically as in A7). When activation finishes the row text changes or disappears without feedback (R5).
- **A9. Badge and subtitle colours.** ✅ `ItemView.swift:58,62` use `.foregroundColor(.gray)` for footnote text. Plain gray on white is about 4:1 and doesn't adapt to Increase Contrast. Use `.secondary` (adapts to Dark Mode and Increase Contrast).

Low

- **A10.** ✅ Empty state: `PlaceholderView.swift:35-36` shows a 60 pt symbol that is read ("tray fill"). Hide it, and size it with `@ScaledMetric` or a text style instead of `.system(size: 60)`.
- **A11.** ✅ Custom actions on loan rows: offer "Renew" and "Bookmark" via `.accessibilityActions` (or real `.swipeActions` / `.contextMenu`, which VoiceOver exposes as actions for free) so a VoiceOver user can renew from the list without opening the detail.
- **A12.** ✅ A custom rotor "Due soon" (`.accessibilityRotor`) over the loans of all accounts, once A1 exists.

Loan detail (sheet from a loan row, or from Spotlight via `BTLBApp.swift:207-219`): `Packages/Loans/Sources/Loans/Loan/LoanDetailView.swift`, `LoanViewModel.swift`, `Packages/LibraryUI/Sources/LibraryUI/ProgressButton.swift`, `PairView.swift`, `BlurredAsyncImage.swift`, `ExpirationNotificationView.swift`.

High

- **A13. Renewal failure isn't exposed.** ✅ `LoanViewModel.swift:92-94` sets a red `exclamationmark` icon and a haptic. `renewButtonAccessibilityLabel` (`LoanDetailView.swift:182-190`) has no failure case, so the label stays "renew". Add a "renewal failed" label (or value) and an announcement (R2). Success gets an announcement too, with the new due date.
- **A14. Renewal that throws leaves the button spinning.** ✅ `LoanDetailView.swift:105-108` and `:151-154` call `try await viewModel.renew()` inside a `Task` and drop the error. If `service.renew` throws, `progressButtonState` stays `.animating`, the button stays disabled and nothing is said. Catch it in `LoanViewModel.renew()` and treat it like `.failure`. (Functional bug, found while tracing the announcement location.)

Medium

- **A15. Key/value pairs are two stops each.** ✅ `PairView.swift:24-40`: "Loaned until" and the date are separate elements. Combine them (`.accessibilityElement(children: .combine)`) when the value isn't a link; keep links separately focusable. Also add the relative due status (A1) to "Loaned until".
- **A16. Cover image is read twice or as "image".** ✅ `BlurredAsyncImage.swift:24-38` renders the same image twice (blurred background and foreground) without a label. Hide the blurred copy and the foreground one too (the title follows), or label the foreground "Cover of <title>".
- **A17. Title isn't a heading.** ✅ `LoanDetailView.swift:39` "title - subtitle" in `.headline`: add `.isHeader` and read it without the " - " separator.
- **A18. Reduce Motion.** ✅ `ProgressButton.swift:13-16,35-40` rotates forever. With `accessibilityReduceMotion` show a static symbol (or a `ProgressView`) instead. Same component is used for every renew button.
- **A19. Success and failure tint only.** ✅ (no change needed, covered by A13) `ProgressButton.swift:41-47` relies on green and red plus symbol shape. The shapes differ, so it passes Differentiate Without Color, but the labels must say it (A13).
- **A20. Bookmark toggle.** ✅ `LoanDetailView.swift:83-95`, `:127-139`: label switches between "bookmark" and "remove bookmark". Prefer a stable label "Bookmark" with `.accessibilityAddTraits(.isToggle)` and the selected state, so VoiceOver says "Bookmark, toggle, on" and speaks the change itself. Note the UI tests tap these by label (`BTLBUITests/AppPageModel.swift:116,120`).

Low

- **A21.** ✅ `ExpirationNotificationView.swift:23` reads "clock badge" before the text. Hide the symbol.
- **A22.** ✅ "n\a" for a missing volume (`LoanDetailView.swift:52`) is read as "n backslash a". Hide the row or say "none".

Accounts, add and edit (sheet from the add button; editor via the header): `Packages/Accounts/Sources/Accounts/CreateAccount/*`, `EditAccount/*`, `Avatars/*`, `CommonViews/LibraryButton.swift`, `Packages/LibraryUI/Sources/LibraryUI/ValueEditView.swift`, `RoundedButton.swift`, `ActivityIndicator.swift`, and library selection `Packages/Libraries/Sources/Libraries/LibrarySelection/LibrarySelectionView.swift`.

High

- **A23. Sign-in failure and error sheets don't scroll.** ✅ `SignInFailureView.swift:55-101` and `SignInErrorView.swift:17-45` are a `VStack` with a 60 pt icon, a title, up to four hints and buttons. At accessibility sizes the hints and the "Reset password" button are pushed off screen. Wrap in a `ScrollView` and keep the buttons reachable (for example in `safeAreaInset(edge: .bottom)`).
- **A24. Sign-in button loses its label while loading.** ✅ `RoundedButton.swift:37-43` swaps the label for `ActivityIndicator` (a `UIActivityIndicatorView` without a label), so VoiceOver focus lands on an unnamed button. Keep the label for accessibility (`.accessibilityLabel` from the label, `.accessibilityValue("Signing in")` or similar while loading).
- **A25. Avatar grid uses a tap gesture.** ✅ `AvatarSelectionGridView.swift:33` uses `.onTapGesture` on `AvatarGridItem`, so items have no button trait and no label, and the selection (stroke plus checkmark at `:83`) isn't exposed. Make each item a `Button` with the animal name as label and `.isSelected` for the current one.
- **A26. Avatar edit button has no label and nested buttons.** ✅ `AvatarView.swift:53-60` wraps the image in a `Button`, and `:72-81` adds a second `Button` (`square.and.pencil`) in an overlay, 40×40 pt. VoiceOver finds two buttons for one action and reads the symbol name. Use one button with label "Change avatar" and hide the overlay icon. The visual hit area is below 44×44 pt.

Medium

- **A27. Text fields only have a placeholder.** ✅ `SignInView.swift:61,65` uses the placeholder as the only label, which disappears when typing (also a WCAG 3.3.2 issue). The fields also lack `.textContentType(.username)` / `.password`, which `AccountEditView.swift:49-55` already sets. Add both.
- **A28. Duplicate label in `ValueEditView`.** ✅ `ValueEditView.swift:75-84` shows a `Text(title)` above a field whose label and prompt are the same title, so VoiceOver reads "Username" then "Username, text field". Hide the visual title for accessibility (the field's label carries it).
- **A29. Disabled sign-in button doesn't say why.** ✅ `SignInView.swift:73-74` disables it until a library, user name and password are set. Add a hint ("Select a library and enter your card number and password").
- **A30. Success screen.** ✅ `SignInSuccessView.swift:68` reads the checkmark symbol, `:78` title isn't a heading, `:124` reads "Name bullet Library", `:146` builds "\(amount)€" without currency formatting (VoiceOver reads "2.3 euro sign"). Use `.formatted(.currency(code: "EUR"))` like the charges rows.
- **A31. Activation spinner without label.** ✅ `AccountEditView.swift:121` shows `ActivityIndicator` in the toolbar. Use `ProgressView()` with a label ("Signing in"), and announce the result (R5).
- **A32. Selected library is icon only.** ✅ `LibrarySelectionView.swift:43-46` marks the current library with a `building.columns.circle` symbol. Add `.isSelected` and hide the symbol. Disabled libraries (`:53`) need a hint why ("Not supported for sign-in").
- **A33. Unlocalized accessibility labels.** ✅ `AvatarSelectionContainerView.swift:30,42` use `.accessibilityLabel("Switch to list view")` with a string literal, which is looked up in the **main** bundle, while the key lives in `Packages/Accounts/Sources/Accounts/Resources/Localizable.xcstrings`. German users hear English. Use `Text("...", bundle: .module)`.
- **A34. Page-style avatar picker.** ✅ (no change needed, covered by A25) `AvatarSelectionView.swift:34-41` (page `TabView`): each page's button has no label (A2). The page indicator is adjustable with VoiceOver, so this view is usable once labels exist.
- **A35. Reduce Motion.** ✅ `CreateAccountView.swift:90` (`.animation(.bouncy, ...)`) and the `withAnimation(.smooth)` in `AccountEditView.swift:154`, `AccountDecorationEditView.swift:79` should fall back to no or a cross-fade animation when `accessibilityReduceMotion` is on.

Low

- **A36.** ✅ Decorative 60 pt symbols on `SignInView.swift:46`, `SignInSuccessView.swift:68`, `SignInFailureView.swift:56`, `SignInErrorView.swift:18` and the 30 pt one in `LibraryButton.swift:21-22`: hide them and use `@ScaledMetric`.
- **A37.** ✅ `AccountDecorationEditView.swift:63-65` focuses the name field on appear, which moves VoiceOver focus into a text field and opens the keyboard. Fine for sighted users, abrupt for VoiceOver. Consider skipping the auto-focus when `UIAccessibility.isVoiceOverRunning`.
- **A38.** ✅ Error sheet: `Packages/LibraryUI/Sources/LibraryUI/ErrorView.swift:28` reads "bullet" before each error. `:46` `.fraction(0.4)` detent shows little at large sizes; add `.large`. `:70` falls back to `"\(self)"`, which reads enum case names.

### Bookmarks tab

`Packages/Bookmarks/Sources/Bookmarks/BookmarkListView.swift`, `BookmarkItemView.swift`, `BookmarkDetailView.swift`, AI recommender in `AI/`.

High

- **B1. Recommender button has no label.** ✅ `BookmarkListView.swift:55-59`: icon-only `sparkles` button. Label "Book recommendations" (localized). Voice Control users otherwise have to say "tap sparkles" or use numbers.
- **B2. Bookmark selection for recommendations uses a tap gesture.** ✅ `AI/AiRecommendationBookmarkSelectionCoordinator.swift:52-66`: rows are an `HStack` with `.onTapGesture`, no button trait, and the selected state is a green checkmark vs a gray circle without `.isSelected`. When the limit of 10 is reached (`:104`) further taps are silently ignored. Make rows `Button`s with `.isSelected`, hide the circle symbols, and announce "You can select up to 10 titles" when the limit stops a selection (R8).

Medium

- **B3. Info button label.** ✅ `AiRecommendationBookmarkSelectionCoordinator.swift:80-86`: `info.circle` without a label. Label "About recommendations".
- **B4. Recommender results appear silently.** ✅ `AI/AiRecommenderCoordinator.swift:81-89` switches from the loading view to the list. Move focus to the first recommendation or post `ScreenChanged` (R7). Combine the loading `ProgressView` and its text (`:97-101`) into one element. Hide the decorative symbols at `:121` and `:143`.
- **B5. Bookmark badge reads a symbol name.** ✅ `BookmarkItemView.swift:34` passes `tray.full` or `doc.text.magnifyingglass` as a `.badge` (`ItemView.swift:67-71`). VoiceOver reads the symbol name. Give the badge a label ("From a loan" / "From search").
- **B6. Detail headings and cover.** ✅ `BookmarkDetailView.swift:34` title should be `.isHeader`. Cover image as in A16. Key/value pairs as in A15.
- **B7. Info sheet doesn't scroll.** ✅ `AI/AIRecommendationInfoView.swift:19-36` is a `VStack` with a long description, cut off at large sizes. Wrap in a `ScrollView`. Title (`:20`) should be a heading. `"Feedback"` (`:33`) isn't localized.

Low

- **B8.** ✅ Filtering bookmarks gives no count. When the filter leaves no matches the list is replaced by a placeholder (`BookmarkListView.swift:41-44`) that VoiceOver doesn't reach while focus is in the search field. Optional low-priority announcement of "No matching bookmarks" (R9), not of every count change.
- **B9.** ✅ Bookmarks can only be deleted from the detail screen. A `.swipeActions` delete in the list (VoiceOver exposes it as an action) would help everyone.
- **B10.** ✅ Deleting a bookmark pops back to the list without feedback (R6).

### Search tab

`Packages/Search/Sources/Search/Views/SearchSectionView.swift`, `SearchResultListView.swift`, `Packages/LibraryUI/Sources/LibraryUI/Search/SearchSuggestionListItem.swift`, `SearchResultListItemView.swift`, detail in `Packages/Search/Sources/Search/Search Result/`.

High

- **S1. Detail toolbar buttons have no labels.** ✅ `SearchResultDetailView.swift:120-125`: the bookmark button has only an identifier (`bookmark/unbookmark`), so VoiceOver reads the symbol ("bookmark" for both states). `:132-140`: the availability button encodes "none / some / all available" only in the symbol variant (`checklist.unchecked`, `checklist`, `checklist.checked`) and has no label. Give the bookmark button the same treatment as A20, and the availability button a label "Availability" with the status as value ("All copies available").
- **S2. Search results arrive silently.** ✅ After submit, focus is in the search field (bottom of the screen on iOS 26) and the results load asynchronously (`SearchSectionViewModel.swift:59-78`). Announce the result count (R3).
- **S3. Search history delete button.** ✅ `SearchSuggestionListItem.swift:44-49`: `xmark.circle.fill` without label, small borderless target. Label "Delete search for <term>". Better: make the row one `Button` (select) and offer delete as `.accessibilityAction(named:)` or `.swipeActions`, which also fixes the next point.

Medium

- **S4. History row is four stops.** ✅ `SearchSuggestionListItem.swift:32-65`: term button, delete button, date, hit count. Combine date and count into the row's label ("Neuromancer, 23 results, May 3"). The date format `"MMM d, H:mm:ss"` (`:20`) reads seconds; use a relative or date-only format for the spoken label. Gray text (`:55,61`) as A9.
- **S5. Spinner is recreated on every update.** ✅ `SearchResultListView.swift:38-46` puts `.id(UUID())` on the progress row, so VoiceOver focus on it is lost each redraw. Label the `ProgressView` ("Loading more results") and drop the forced identity if possible.
- **S6. Result covers.** ✅ `SearchResultListItemView.swift:31,54-61` loads a cover for Hamburg results without label. Hide it (the row's title says what it is). Fixed 60×90 frame is fine.
- **S7. Detail title and loading.** ✅ `SearchResultDetailView.swift:32` title should be `.isHeader`. `:50` `ActivityIndicator` has no label. When details finish loading, post `LayoutChanged` so VoiceOver knows content arrived (R7).
- **S8. Unlocalized strings.** ✅ `SearchSectionView.swift:85-104` alert titles and messages ("Technical Error", "Unsupported Library", "Search failed in this library ...") are literals looked up in the main bundle and exist in no string catalog, so everyone gets English. Same for `ItemAvailabilityListView.swift:29` ("No availability information available.", in no catalog) and `:32` ("Availabilities", only in the main catalog while the view is in the package). Move them to `Search.xcstrings`.

Low

- **S9.** ✅ `AvailabilityItemView.swift:19` reads the status symbol before the text that already says the status. Hide it, or combine.
- **S10.** ✅ (no change needed) "Number of results: N" (`SearchResultListView.swift:18`) is a section header, good for the headings rotor. Keep it, the R3 announcement mirrors it.
- **S11.** ✅ (no variant needed, rows use `Color.primary`) `Color("textColor")` (`SearchSectionView.swift:143`) is a main bundle colour used from the package; check it has an Increase Contrast variant (it has none today, see C5).

### More tab

`Packages/More/Sources/More/MoreSectionCoordinator.swift`, settings, about and open source in `Packages/BTLBSettings/Sources/BTLBSettings/Sections/`, sliders and toggles in `Packages/LibraryUI/Sources/LibraryUI/DescriptiveSlider.swift`, `DescriptiveToggle.swift`.

High

- **M1. Notification threshold slider speaks a percentage.** ✅ `DescriptiveSlider.swift:190-200`: `Slider(value: $viewModel.relativeValue)` runs 0...1, so VoiceOver says "40 %" and swipe up/down steps by 10 % of the range. The value is only snapped and saved in `onEditingChanged(false)` (`:196-198`), which VoiceOver adjustments may not trigger, so the setting might not be saved (*verify*). Fix: `.accessibilityValue("3 days")` plus `.accessibilityAdjustableAction` that steps one day and calls `snapToClosestValue()`, or bind the slider to the day value with `step: 1`. The slider's label `Text(viewModel.title)` (`:191`) is missing `bundle:` and reads the raw key (*verify*).
- **M2. Raw keys likely shown.** ✅ `SettingsSectionView.swift:87,99` use `Text("NOTIFICATIONS_NOT_ALLOWED")` and `Text("NOTIFICATIONS_NOT_ALLOWED_DESCRIPTION")` without `bundle: .module`, but the keys only exist in the BTLBSettings catalog. Sighted and VoiceOver users likely see and hear the key (*verify*, it's only shown when notifications aren't authorized).
- **M3. App Store review button has no label.** ✅ `AboutSectionView.swift:42-46`: `star.bubble` icon-only. Label "Write a review".

Medium

- **M4. Toggle descriptions are separate stops.** ✅ `DescriptiveToggle.swift:27-37`: the description is a separate element after the toggle. Make it the toggle's hint, or combine, so it is read with the toggle and not lost when navigating by controls.
- **M5. Disabled notification toggle.** ✅ `SettingsSectionView.swift:72-82` disables and dims the toggle. The explanation and "Open Settings" button come next, which is fine, but the disabled toggle should carry a hint ("Notifications are off in iOS Settings"). The external link icon (`:103`) should be hidden, with an "Opens Settings" hint instead.
- **M6. Date strings.** ✅ `SettingsSectionView.swift:160-182` format with `.full` date and `.medium` time and interpolate into a `LocalizedStringKey`: long for VoiceOver ("Sunday, November 29, 2026 at 10:15:32 AM"). Use a relative format ("2 hours ago") or date and short time.
- **M7. Reduce Motion on the launch refresh screen.** ✅ `Packages/More/Sources/More/AppRefreshingView/AppRefreshingView.swift:23-40` bounces the book symbol forever. Static when Reduce Motion is on. `:19` `Text("bɪtlɪb")` (IPA) is read letter by letter: add `.accessibilityLabel("BTLB")`, and hide the symbol.
- **M8. Headings on About.** ✅ `AboutSectionView.swift:69` `ABOUT_TITLE` is a plain `Text`; make it a heading. The other section headers (`:84,95,111,122`) are `ItemView`s in `Section` headers; check they get the header trait (*verify*, List section headers normally do).

Low

- **M9.** ✅ "Open Source" in the More list (`MoreSectionCoordinator.swift:91`) is a literal, so the row stays English while the screen title is localized.
- **M10.** ✅ `OpenSourceSectionView.swift:215-226`: the `arrow.up.forward` symbols after links are read. Hide them; links already have the link trait.
- **M11.** ✅ Version button (`SettingsSectionView.swift:219-225`) is `.caption2` and opens GitHub. Add a hint "Opens the commit on GitHub".
- **M12.** ✅ `MoreList` puts a `NavigationStack` (`MoreSectionCoordinator.swift:35`) inside the tab's `NavigationStack` (`BTLBApp.swift:184-188`). Not an accessibility bug as such, but nested stacks can produce two navigation bars or a back button that VoiceOver finds twice (*verify*).

### App-wide, widgets and App Intents

- **W1 (High). Widget numbers without context.** ✅ `BTLBWidget/Widgets/TinyEntryView.swift:39-46` (circular) shows only the day count digits and a book symbol: VoiceOver reads "3, book". Give the whole widget one label ("3 days until next return"). Small, medium and large (`SmallEntryView.swift`, `MediumEntryView.swift`, `LargeEntryView.swift`) should `.accessibilityElement(children: .combine)` the count and subtitle, and hide the `book` symbols (`SmallEntryView.swift:63`, `MediumEntryView.swift:70`, `LargeEntryView.swift:123`, `ErrorView.swift:70`).
- **W2 (High). Panda emoji when there is no loan.** ✅ `Packages/Utilities/Sources/Utilities/Widget/WidgetState.swift:55,71` return a panda emoji, which VoiceOver reads as "panda face". Label it "No loans".
- **W3 (Medium). Overdue reads as a negative number.** ✅ `daysUntilNextReturnDateDigits` and `Localization.daysText` (`WidgetState.swift:70-87`) don't handle past dates, so an overdue loan likely reads "minus 2 days" (*verify*). Say "Overdue" in text (also helps sighted users).
- **W4 (Medium). "Updated" time.** ✅ `Text(viewModel.lastUpdate, style: .offset)` (`SmallEntryView.swift:55`, `MediumEntryView.swift:62`, `LargeEntryView.swift:115`) reads "plus 2 hours". `.relative` reads "2 hours ago".
- **W5 (Low).** ✅ Large widget rows (`LargeEntryView.swift:93`) read "3. Dec.: Title"; fine, but `…` (`:102`) is read as "ellipsis": label it "and N more".
- **I1 (Medium). Renew intent answers with a view only.** ✅ `Intents/RenewIntent.swift:42,47,77` return `.result(view:)` without a dialog. With Siri on AirPods, CarPlay or "Type to Siri" with VoiceOver, there is nothing spoken. Return `.result(dialog:view:)` with the same sentence the snippet shows. The snippet icons (`Packages/BTLBIntents/Sources/BTLBIntents/Renew*View.swift`) should be hidden from accessibility.
- **G1 (Medium). Launch refresh swaps the whole UI.** ✅ `BTLBApp.swift:123-124` shows `AppRefreshingView` while `BTLBAppViewModel.swift:88-106` refreshes, then replaces it with the tabs. Post `ScreenChanged` when the tabs appear so VoiceOver focus doesn't stay on a removed element (R4).
- **G2 (Low).** ✅ `AppRefreshingView.swift` in the app target (a `UIView` stub not in the project file) has the same name as the SwiftUI view in `More`. Not an accessibility issue; delete when touching this area to avoid confusion.

## Announcements guidance

### Principles

Based on Apple's Human Interface Guidelines (Accessibility, VoiceOver) and the WWDC sessions on SwiftUI accessibility:

1. **Announce the result of an action a person started, when focus doesn't move and nothing else would tell them.** Typical: an async action that finishes later in place (renewal, refresh, deleting from a detail screen that pops back).
2. **Prefer moving focus over announcing when new content appears.** If a sheet, alert or new screen appears, VoiceOver already moves there and reads it. If content replaces a placeholder on the same screen, use `@AccessibilityFocusState` to put focus on the new content, or post `AccessibilityNotification.ScreenChanged(nil)` (whole screen changed) / `.LayoutChanged(element)` (part of the screen changed).
3. **Don't announce what is already said.** Sheets, alerts, confirmation dialogs, `.isToggle` state changes, value changes of the focused control, and labels that change on the focused element are spoken by the system. An extra announcement makes VoiceOver speak twice.
4. **One short sentence, result first.** "Renewed. Due December 20." not "The renewal of the item was successful and ...". Localized in all six languages, plurals via the string catalog.
5. **Use priority deliberately** (iOS 17, `AttributedString.accessibilitySpeechAnnouncementPriority`):
   - `.high`: errors and things that need attention; interrupts current speech and isn't interrupted.
   - `.default`: results of an action the person started.
   - `.low`: nice to know; queued and dropped if something else is spoken.
6. **Timing.** An announcement posted in the same run loop as a layout change or right when a refresh indicator disappears can be cut off by VoiceOver reading the new focus. Post after the state change has been applied; on device check whether a short delay (about 0.3-0.5 s) is needed (*verify*).
7. **Only when the app is in the foreground and the person is there.** Background results go into local notifications (which BTLB already sends), not announcements.
8. **Announcements are not a substitute for visible feedback.** Where sighted users get none either (a refresh that changed nothing, a failed throw in A14), fix the visual state too.

### A small helper

Put one helper in `LibraryUI` (after raising its platform to iOS 17, see "Deployment target"), so priority and localization are handled once:

```swift
@MainActor
public enum Announcer {
    public static func announce(_ message: String, priority: AccessibilityPriority = .default) {
        var text = AttributedString(message)
        text.accessibilitySpeechAnnouncementPriority = priority
        AccessibilityNotification.Announcement(text).post()
    }
}
```

Build the message in the view model as a pure function of the result (for example `RefreshAnnouncement.message(for: UpdateResult) -> String?`), so it is unit-testable without VoiceOver, and post from the view model or view.

### Where to announce, and where not

| # | Event | Recommendation | Where | Priority |
|---|---|---|---|---|
| R1 ✅ | Pull-to-refresh on Accounts finishes **without errors** | **Announce** a one-line summary. The system refresh control gives a start cue but nothing on completion (*verify*), and the list changes under the person's focus. Examples: "Accounts updated. 2 loans due within 3 days." / "Accounts updated. No changes." Use `UpdateResult.hasChanges` and the loans data; keep it to one sentence, don't list titles. | `Packages/Accounts/Sources/Accounts/Section/AccountsSectionViewModel.swift:31-42`, after `errors` is set and only if `errors.isEmpty` | `.default` |
| R1b ✅ | Pull-to-refresh finishes **with errors** | **Don't announce.** The `ErrorView` sheet opens (`AccountsSectionView.swift:67-69`) and VoiceOver moves into it. Do make the sheet title a heading and its text meaningful (A38). | | |
| R2 ✅ | Renewal in loan detail succeeds / fails | **Announce.** Focus is on the renew button after the confirmation dialog closes, the change is a colour and icon swap and a haptic. Success: "Renewed. Now due December 20." Failure: "Renewal failed. <reason if known>". Also fix the label (A13) so re-reading the button agrees. | `Packages/Loans/Sources/Loans/Loan/LoanViewModel.swift:85-91` (success, after `loan = newLoan`), `:92-94` (failure), and the new catch for thrown errors (A14) | success `.default`, failure `.high` |
| R2b ✅ | Renew App Intent (Siri, Shortcuts) | **No announcement**, use the intent's `dialog` (I1). | `Intents/RenewIntent.swift:42,47,77` | |
| R3 ✅ | Search finishes | **Announce the count**, focus stays in the search field. "23 results for Neuromancer" / "No results for Neuromancer". Not for further pages loaded while scrolling (that would be chatty). Errors: the "Technical Error" alert appears, so no announcement. | `Packages/Search/Sources/Search/SearchSectionViewModel.swift:69-72`, after `state = .results`, using `currentSearchResultList?.maxResults` | `.default` |
| R4 ✅ | Launch refresh finishes (`AppRefreshingView` replaced by tabs) | **Post `ScreenChanged`**, not an announcement. On failure the "Refresh Error" alert appears already. | `BTLBAppViewModel.swift:95-104`, when `state = .idle` | |
| R5 ✅ | Account activation finishes (account editor toolbar, inactive account row) | **Announce success** ("Signed in. Account activated."), the toolbar button changes text but focus is elsewhere. Failure opens `SignInFailureView` / `SignInErrorView` sheets in the editor, so no announcement there. In `InactiveAccountView` failure is shown in place as text, so **announce** that text. | `Packages/Accounts/Sources/Accounts/EditAccount/AccountEditViewModel.swift:197` (success), `Packages/LibraryUI/Sources/LibraryUI/InactiveAccountView.swift:46-48` (after `await accountActivating.activate`) | success `.default`, in-place failure `.high` |
| R5b ✅ | Adding an account (sign-in sheet) succeeds | **Move focus**, don't announce. `CreateAccountView` replaces `SignInView` with `SignInSuccessView` in the same sheet (`CreateAccountView.swift:79-88`). Put `@AccessibilityFocusState` on the success title (`SignInSuccessView.swift:78`) and make it a heading. | | |
| R5c ✅ | Sign-in fails / errors | **Nothing extra.** Sheets open (`SignInView.swift:86-91`) and VoiceOver reads them. Make their titles headings and make them scroll (A23). | | |
| R6 ✅ | Account or bookmark deleted from its detail screen | **Announce**, the screen pops and focus lands somewhere in the list. "Account Kim deleted." / "Bookmark removed." | `Packages/Accounts/Sources/Accounts/EditAccount/AccountEditView.swift:142-147` (after `deleteAccount()`, before `dismiss()`), `Packages/Bookmarks/Sources/Bookmarks/BookmarkViewModel.swift:27-29` (or where the `.delete` event is handled) | `.default` |
| R6b ✅ | Bookmark toggled (loan detail, search result detail) | **No announcement**: make the button a toggle with `.isToggle` (A20, S1), VoiceOver then speaks the new state. | | |
| R7 ✅ | AI recommendations or search result details finish loading | **Move focus / `LayoutChanged`**: to the first recommendation (`AiRecommenderCoordinator.swift:103-107`) or the first detail pair (`SearchResultDetailView.swift:52-56`). Error text appears in place in the recommender (`:141-150`): **announce** it. | | error `.high` |
| R8 ✅ | AI selection limit reached | **Announce** "You can select up to 10 titles" when a tap is ignored. | `AiRecommendationBookmarkSelectionCoordinator.swift:104` (`else` branch) | `.default` |
| R9 ✅ | Bookmark filter result count | **Mostly silent.** Optionally announce "No matching bookmarks" once when the filter goes to zero, debounced. Don't announce every count change while typing. | `BookmarkListView.swift:48-50` | `.low` |
| R10 ✅ | Search history entry deleted | **Silent** if deleting is a custom action or swipe action (VoiceOver confirms those). If it stays a button, `.low` "Deleted". | `SearchSectionView.swift:140-142` | `.low` |
| R11 ✅ | Background account sync (`AppDelegate`, `BTLBNotificationService`) | **Never announce.** The person isn't in the app. Results go through local notifications, which VoiceOver reads on the lock screen. Make those texts self-contained ("2 loans due tomorrow at Bücherhallen Hamburg"). (no change needed, nothing announces in `AppDelegate` or `BTLBNotificationService`) | | |
| R12 ✅ | Settings toggles, slider | **Silent.** The system speaks toggle state and slider value (once M1 gives the slider a real value). (no change needed, nothing announces in Settings) | | |

## Cross-cutting work

- **C1. Labels for every icon-only control and meaningful image.** ✅ Rule: `Image(systemName:)` inside a `Button` needs a label; decorative images get `.accessibilityHidden(true)` or `Image(decorative:)`. List of today's gaps: B1, B3, S1, S3, M3, A2, A26, W1. Labels always come from the package's string catalog with `bundle: .module` (A33, M1, M2 are the result of forgetting this). The search catalogue button now takes its label from the Search package too.
- **C2. Traits and grouping.** ✅ (no change needed, all listed traits and groupings are in place) `.isHeader` on screen titles that are in the content (A5, A17, A30, B6, B7, S7, M8, sign-in titles), `.isSelected` on choices (A25, A32, B2), `.isToggle` for bookmark buttons (A20, S1), `.accessibilityElement(children: .combine)` on rows that read as one thing (A7, A15, S4, widgets).
- **C3. No tap gestures as buttons.** ✅ Replace `.onTapGesture` with `Button` (A25, B2). A short lint (a `grep` in `ci_scripts` or a SwiftLint custom rule for `onTapGesture` in `Packages/*/Sources`) keeps it that way. `ci_scripts/lint_tap_gestures.sh` does this and runs first in `ci_post_clone.sh`; a line can opt out with `lint: allow onTapGesture` and a reason.
- **C4. Dynamic Type.** ✅ Wrap fixed `VStack` screens in `ScrollView` (A23, B7), switch `HStack` rows to vertical at accessibility sizes (A7, A8, S4), replace `.font(.system(size:))` for icons with text styles or `@ScaledMetric` (A10, A36). Add previews at `.accessibility3` and `.accessibility5` for the touched views (`#Preview` with `.environment(\.dynamicTypeSize, .accessibility5)`). Done for the charge rows and item rows (both sizes), the placeholder and the sign-in screens; `InactiveAccountView` has none because it needs an account mock, its layout is the `AdaptiveStack` preview.
- **C5. Contrast and colour.** ✅ Replace `.gray` with `.secondary` (A9, S4). Add High Contrast appearances to the custom colour sets (`Packages/LibraryUI/Sources/LibraryUI/Resources/Colors.xcassets/*`, `Assets.xcassets/Colors/textColor`). Never use colour as the only signal for due status (A1) or renewal results (A13, A19). The light colours were black and near-white already; the High Contrast variants make them pure black and white and turn the dark button fill from dark gray to black. The last `.gray` that carried meaning (the unselected circle in the recommender selection) is `.secondary` now.
- **C6. Reduce Motion.** ✅ Read `@Environment(\.accessibilityReduceMotion)` in `ProgressButton` (A18), `AppRefreshingView` (M7) and the sheet/avatar animations (A35). Reduce Transparency needs nothing as long as only system materials are used. The avatar grid scrolls to the selected avatar without animation too.
- **C7. Announcement helper and messages** ✅ (no change needed) (see above), unit-tested message builders.
- **C8. Hit targets.** ✅ (no change needed, the whole avatar of at least 50 pt is the button, the delete button has a 44 pt frame) At least 44×44 pt for the avatar edit button (A26) and the search history delete button (S3).
- **C9. Voice Control.** ✅ Visible text labels match the accessibility labels already; for icon-only buttons add `accessibilityInputLabels` with short alternatives where the label is long (e.g. "Renew", "Bookmark", "Availability"). Added to renew, the search catalogue, add and delete account, the avatar list and grid switches, change avatar, delete bookmark, the recommender and its info button, and write a review. Bookmark, availability and export are one word already.
- **C10. Localization of accessibility strings.** ✅ All new labels, hints, values and announcements in all six languages (en, de, es, fr, tr, uk) like the existing keys, with plural variations for counts.
- **C11. App Store Accessibility Nutrition Labels.** Once Phase 1 and 2 are done, the app can honestly declare VoiceOver, Voice Control, Larger Text, Dark Interface, Differentiate Without Color, Sufficient Contrast and Reduced Motion in App Store Connect. Use the Phase 4 checklist as evidence. With C1-C10 done, these can be declared once Phase 4 confirms them on a device: VoiceOver, Voice Control, Larger Text, Dark Interface, Differentiate Without Color Alone, Sufficient Contrast and Reduced Motion. Captions and Audio Descriptions don't apply, the app plays no video or audio.

## Phases

0. **Foundations** (no visible change)
   1. ✅ Raise `LibraryUI` (and the other packages that will get accessibility code) to `.iOS(.v17)` or higher in `Package.swift`.
   2. ✅ Add `Announcer` to `LibraryUI`.
   3. ✅ Add an accessibility audit UI test (see "Testing") and get the UI tests into a test plan, so there is a baseline.
1. **High**: everything a VoiceOver user can't do or is misled by.
   - Labels: B1, S1, S3, M3, A2, A26, W1, W2.
   - Renewal: A13, A14 and announcements R2.
   - Refresh and search announcements R1, R3; launch R4.
   - Due status text: A1 (needs a design decision, see open questions).
   - Slider: M1. Raw keys: M2, S8, A33.
   - Scrolling sheets: A23, B7. Loading button label: A24. Tap gestures: A25, B2.
   - Adjust the UI tests that tap by label (`AppPageModel.swift:112-124`, `BTLBUITests.swift:254,280`) in the same change.
2. **Medium**: noise, structure, Dynamic Type layouts, Reduce Motion.
   - Grouping and headings: A4, A5, A7, A15, A17, B6, S4, S7, M4, M8, widgets W3, W4.
   - Remaining announcements and focus: R5-R8.
   - Dynamic Type rows: A7, A8, S4. Reduce Motion: A18, A35, M7. Contrast: A9.
   - Forms: A27-A32. Intent dialog: I1.
3. **Low**: rotor "Due soon" (A12), custom actions and swipe actions (A11, B9, S3), decorative symbols (A10, A21, A36, M10), R9, R10, M9, M11, W5, High Contrast colour sets (C5), Nutrition Labels (C11).
4. **Verification pass** on device with the checklist below, then release notes.

Each phase is a handful of small commits by area (one per tab), so they can be reviewed and tested on their own.

## Testing

### Manual VoiceOver checklist (device, German and English)

For each tab, with VoiceOver on and Screen Curtain (three-finger triple-tap) on for at least one pass:

- **Accounts**: swipe through the list; each account header is a heading and a button, says name, number of loans and library, no "avatar-..." text. Each loan says title, shelf mark, due date and due status, one stop per loan. Charges read as "reason, amount". Three-finger swipe down to refresh: one summary is spoken when done. Open a loan, renew: confirmation dialog, then "Renewed. Now due ..." (or "Renewal failed ..."). Bookmark toggle says on/off.
- **Add account**: every field has a spoken label, sign-in button says why it's disabled, while signing in the button still has a name, success screen gets focus on its title, failure screen can be read to the end at the largest text size.
- **Edit account**: avatar button says "Change avatar" once; avatar picker items say the animal and "selected"; delete says "Account ... deleted" after returning to the list.
- **Bookmarks**: rows have no symbol names; recommender button has a name; selection rows are buttons with "selected"; the limit is announced; results get focus when loaded.
- **Search**: submit a search, the count is spoken; history rows read as one element with a delete action; detail buttons say "Bookmark, toggle" and "Availability, <status>".
- **More**: slider reads "N days", adjusting with swipe up/down changes by one day and is saved (leave and reopen Settings); all texts are localized; review button has a name.
- **Widgets**: lock screen circular, small, medium and large read as one sentence each, "No loans" without loans, "Overdue" with an overdue loan.
- **Siri**: "Renew with BTLB" via AirPods speaks the result.

Also with: Larger Text at the maximum accessibility size (nothing cut off, every button reachable), Bold Text, Increase Contrast, Differentiate Without Color, Reduce Motion (no spinning or bouncing), Smart Invert (avatars and covers are not inverted, add `.accessibilityIgnoresInvertColors()` to them if they are), Voice Control ("Show names": every button has a speakable name), Switch Control (all actions reachable in a sensible order).

### Accessibility Inspector

In the simulator, Xcode > Open Developer Tool > Accessibility Inspector: run **Audit** on each screen above, and use the inspection pointer to check labels, traits and values of the controls listed in the findings. Use the Settings panel of the inspector to switch Dynamic Type, Increase Contrast and Reduce Motion without leaving the app.

### Automated

- **`performAccessibilityAudit()`** (Xcode 15+, needs iOS 17 on the test device; the UI test target builds for iOS 26, so it's available). Add `BTLBUITests/AccessibilityAuditTests.swift` that reuses the stubbed network setup in `BTLBUITests.swift:90-114` and the demo account login, navigates to each tab and the main detail screens, and calls `try app.performAccessibilityAudit()` on each. Start with all audit types; if `.contrast` or `.textClipped` report system UI false positives, filter them in the issue handler by element rather than turning the type off.
- **The UI tests aren't in any test plan** (`BTLB.xctestplan`, `BTLBTests.xctestplan` contain no `BTLBUITests`), so they don't run in Xcode Cloud. Add a separate `BTLBUITests.xctestplan` (or a configuration in `BTLB.xctestplan`) that runs them, at least before releases.
- **Find elements by identifier, check labels separately.** The existing UI tests find buttons by their German accessibility label ("verlängern", "verlängert", "Lesezeichen hinzufügen", "Katalog für die Suche auswählen"), which ties every label change to a test change. Give the controls touched here stable `accessibilityIdentifier`s, drive the tests with them, and assert the labels in a few dedicated checks.
- **Unit tests** for the announcement message builders (refresh summary, renewal result, search count) in the existing test targets of `Loans`, `Search` and `Accounts` (where `Accounts` has none yet, add one), including singular/plural and the "no changes" case.
- **Previews** at accessibility text sizes for the views changed in Phase 1 and 2, as a quick manual check while developing.

## Open questions and risks

1. **Due status (A1) is a visible design change.** Wording ("Due tomorrow", "Overdue"), whether there is colour, and how it fits on a row at large sizes need a decision. A VoiceOver-only label is the fallback, but the status helps everyone.
2. **How chatty should R1 be?** Proposal: always one sentence after a manual refresh, including "No changes", because the person asked for it. Never after the automatic launch refresh (R4 is a focus change only). Decide whether "2 loans due within N days" uses the notification threshold from Settings.
3. **Announcement timing** after `refreshable` and after a confirmation dialog closes needs a device check; it might need a short delay.
4. **Label changes break UI tests** (see "Automated"). Plan the test changes with Phase 1.
5. **The slider fix (M1)** may change how the saved threshold is written; the settings tests should cover the conversion between days and slider position.
6. **Package platform bump** (Phase 0) is harmless for the app (iOS 26) but changes what the packages can be built for on their own, e.g. for previews or package tests on an older simulator.
7. Nothing here was checked with VoiceOver; items marked *verify* may turn out fine or worse on device.
