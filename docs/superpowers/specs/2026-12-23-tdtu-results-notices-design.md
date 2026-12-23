# TDTU · Results and notices

[Approved phone layouts](../plans/2026-12-23-tdtu-preview.html) · Operate mode. Students need to see what is outstanding and where to act, then scan university notices by title, sender and date. The preview illustrates content, not new navigation or data. Sender examples are illustrative.

## Approaches

- **Results:** Choose the richer dark red verdict with a bright leading rosette over the solid coral alternative. Keep each unmet requirement once in the yellow group, including its status. Keep the remaining statuses below.
- **Notices:** Plain metadata lost the sender badge. A stretched badge wastes space even while truncating the name. Keep the teal badge, fit it to the text, and let the date constrain its maximum width. Prefer a compact preview to more lines of text.

## Results

Keep the cached indication, loading, empty, retry and optional course note. Give the verdict a larger, heavier value, a solid leading rosette and 32 dp corners. Use deep red with coral accents for a negative result in dark mode. Keep the source verdict, localized label and distinct positive, negative and neutral semantics. The verdict itself is not clickable.

Only when at least one component is negative, show a bright amber disclosure with a scalloped warning icon and localized heading. Start collapsed for each newly opened course. Tap anywhere on the heading to show or hide the connected sections in Online study, Practice, Attendance order. Preserve expansion on same-course redraws. Use a down/up chevron, rounded outer corners when closed and tight joining corners when open. Announce the state and exclude hidden content from focus. Keep independent statuses and the course note outside the disclosure.

Lead each section with a subject icon and localized title. Place its original status in a compact, noninteractive badge immediately beside the title, even when all values match. Do not pool statuses in the header or align them to the far edge. Wrap the badge below the title if needed. Remove the duplicated subject prefix from each reason in both languages, retaining the factual text. Dates are supporting text with a clock, not buttons. Use a tonal pill action with a directional icon and a 48 dp minimum target for Online and Reports. Attendance has no action. Preserve current submission selection and date formatting.

Passed, missing or unrecognized components remain in the existing neutral breakdown in their existing relative order. Never infer a failure from the overall result alone. No empty containers or duplicates.

## Notices

Keep one tappable row per source item, including similar-looking notices. Reserve the unread gutter in both states. Use at most two title lines and one optional preview line. Remove the trailing chevron. Keep the important marker when applicable. Size the sender badge to the actual name plus padding; truncate at the end only on measured overflow. Keep the date complete and end-aligned; allow stacking for large text. Omit missing fields without blank strips. Preserve the full sender for search, reading and TalkBack.

## Constraints

- Native Java Android Views; reuse M3e components, typography and theme colors. No new dependencies.
- Support English and Vietnamese, light and dark themes, 320 dp and 390 dp widths, and 1.0× and 2.0× font scales.
- Preserve API data, sorting, navigation, filters, read-state updates, pagination and accessibility. No new claims or synthetic actions.
