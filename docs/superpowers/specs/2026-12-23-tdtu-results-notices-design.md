# TDTU · Results and notices

[Approved phone layouts](../plans/2026-12-23-tdtu-preview.html) · Operate mode. Students need to see what is outstanding and where to act, then scan university notices by title, sender and date. The preview illustrates content, not new navigation or data. Sender examples are illustrative.

## Approaches

- **Results:** A compact verdict and neutral list removed too much of the existing identity. Keeping both the warning and all three status rows repeated the work of reading each requirement. Keep the original overall result card unchanged and put each unmet requirement once in the yellow card, including its status. Keep the remaining statuses below.
- **Notices:** Plain metadata lost the sender badge. A stretched badge wastes space even while truncating the name. Keep the teal badge, fit it to the text, and let the date constrain its maximum width. Prefer a compact preview to more lines of text.

## Results

Keep the cached indication, loading, empty, retry, overall verdict and optional course note. The original icon, shape, label, color and typography of the verdict are out of scope. Use the existing yellow surface, information icon and localized heading only when at least one component is negative. Order those sections Online study, Practice, Attendance. Use thin dividers between sections, not more cards. Put the localized requirement opposite its original status; stack on narrow widths when needed. Remove the duplicated subject prefix from each reason in both languages, retaining the factual text. Dates are supporting text with a clock, not buttons. Use a text action with a directional icon and a 48 dp minimum target for Online and Reports. Attendance has no action. Preserve current submission selection and date formatting.

Passed, missing or unrecognized components remain in the existing neutral breakdown in their existing relative order. Never infer a failure from the overall result alone. No empty containers or duplicates.

## Notices

Keep one tappable row per source item, including similar-looking notices. Reserve the unread gutter in both states. Use at most two title lines and one optional preview line. Remove the trailing chevron. Keep the important marker when applicable. Size the sender badge to the actual name plus padding; truncate at the end only on measured overflow. Keep the date complete and end-aligned; allow stacking for large text. Omit missing fields without blank strips. Preserve the full sender for search, reading and TalkBack.

## Constraints

- Native Java Android Views; reuse M3e components, typography and theme colors. No new dependencies.
- Support English and Vietnamese, light and dark themes, 320 dp and 390 dp widths, and 1.0× and 2.0× font scales.
- Preserve API data, sorting, navigation, filters, read-state updates, pagination and accessibility. No new claims or synthetic actions.
