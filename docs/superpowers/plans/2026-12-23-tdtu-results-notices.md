# TDTU Results and Notices Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Keep the overall verdict, organize outstanding requirements inside the yellow card, and make compact notice rows show as much of the sender name as fits without stretching the badge.

**Architecture:** Change only the two screen renderers and the bilingual reason strings. Reuse the existing status classification, `SegmentedListContainer`, pill builder and tab callbacks. The approved [static preview](2026-12-23-tdtu-preview.html) illustrates the all-negative case; the original Android overall card is authoritative.

**Tech Stack:** Android Java Views, M3e, Gradle, JUnit Jupiter, device or emulator with the patched app.

**Spec:** [Approved design](../specs/2026-12-23-tdtu-results-notices-design.md)

## Global Constraints

- Native Java Android Views; reuse M3e components, typography and theme colors. No new dependencies.
- Support English and Vietnamese, light and dark themes, 320 dp and 390 dp widths, and 1.0× and 2.0× font scales.
- Preserve API data, sorting, navigation, filters, read-state updates, pagination and accessibility. No new claims or synthetic actions.

## Review Focus

1. Short, long and absent sender names: natural pill width, no arbitrary cutoff, complete date (Task 2).
2. Mixed, missing or overall-only negative results: every component once, never an empty warning (Task 1).
3. Practice data missing, submitted or awaiting upload: correct explanation and optional deadline (Task 1).
4. Important, unread and read notices at large text: no collisions or title shift (Task 2).
5. Long bilingual action labels and dates: readable, separately focusable actions, no fake attendance action (Task 1).

## File map and checks

Paths below are relative to `extensions/extension/src/`. Run commands from the repository root. JVM tests cover strings and data, not Android view measurement. For each task, use the same course or notice data before and after applying the patch; capture the relevant area at the widths, scales, languages and themes above. Do not commit student data.

### Task 1: Give each unmet requirement a section in the existing yellow card

**Files:**
- Modify `main/java/me/toidicakhia/extension/tdtu/m3e/screens/M3eSkillsRenderer.java` — result composition only.
- Modify `main/java/me/toidicakhia/extension/tdtu/m3e/data/TdtuM3eStrings.java` — four reason values in both languages.
- Test `test/java/me/toidicakhia/extension/tdtu/TdtuSkillsLogicTest.java` — localized reasons.

**Interfaces:** Consume `classifyStatusTone(String)`, `formatDueBadge(String, long)` and `switchCourseTab(int)` unchanged. Keep `private void buildTabResults(LinearLayout parent)` and `private View buildResultWhyCard(int onlineTone, int attTone, int practiceTone)`; no public interface changes.

- [ ] **1. Add a regression test for doubled subject labels.** Keep the heading and existing key coverage. Use the existing `@Test` import:

```java
@Test
void inlineReasonsDoNotRepeatRequirementHeadings() {
    for (boolean vi : new boolean[]{true, false}) {
        for (String suffix : new String[]{"online", "practice_generic", "practice_unsubmitted", "attendance"}) {
            String key = "skills_result_reason_" + suffix;
            String subject = suffix.startsWith("practice") ? "practice" : suffix;
            String reason = TdtuM3eStrings.get(key, vi);
            assertFalse(reason.startsWith(TdtuM3eStrings.get("skills_results_" + subject, vi) + ":"), reason);
        }
    }
}
```

- [ ] **2. Establish the failure.** `./gradlew :extensions:extension:testDebugUnitTest --tests 'me.toidicakhia.extension.tdtu.TdtuSkillsLogicTest.inlineReasonsDoNotRepeatRequirementHeadings'` should fail on a repeated prefix. In the original UI, note that negative components appear both in the warning and in the breakdown.
- [ ] **3. Partition by component tone.** In `buildTabResults`, leave everything through `parent.addView(hero, …)` untouched. Compute the three tones once. Add the yellow card only for negative components; use the existing breakdown only for nonnegative components in Online, Attendance, Practice order. Skip the breakdown if empty. Preserve the note. Do not change the classifier or shared status pills.
- [ ] **4. Recompose `buildResultWhyCard`.** Keep its header, 16 dp padding, 24 dp corners and caution colors. Add sections for negative components in Online, Practice, Attendance order. Use a 1 dp low-opacity divider only between sections. Place `TITLE_SMALL` label and original `LABEL_LARGE` status opposite each other; stack if their measured widths plus 10 dp exceed the content width. Use `BODY_MEDIUM` for reasons, 4 dp below the title. Remove only the leading subject and colon from the four existing localized values, not at runtime.
- [ ] **5. Keep dates and actions with their section.** Retain the online course fallback and first-unsubmitted/first-available submission selection, existing date checks and formatting. Render optional clock and wrapping date 8 dp below the reason. Use `M3eScreenKit.createPillButton` with transparent fill, caution foreground, start alignment, no horizontal inset and a trailing `CHEVRON_RIGHT`; retain the ripple, button semantics and minimum 48 dp height. Online opens `TAB_ONLINE`, Practice opens `TAB_REPORTS`, Attendance has neither button nor deadline.
- [ ] **6. Run** `./gradlew :extensions:extension:testDebugUnitTest --tests 'me.toidicakhia.extension.tdtu.TdtuSkillsLogicTest'`. Expect `BUILD SUCCESSFUL`, including string symmetry and submission/date tests.
- [ ] **7. Verify on Android.** All negative → three yellow sections, two dividers and no breakdown. Only Practice negative → one section, two neutral rows. Negative overall with no negative components → no warning. Test empty, uploaded and unsubmitted reports with and without a deadline. Verify unchanged cached, loading, retry, empty and note states. Compare the overall card to baseline. Check TalkBack, both destinations, return scroll position, wrapping and contrast in both themes.
- [ ] **8. Commit only these three files:** `fix(tdtu): group result reasons and actions in the yellow card`.

### Task 2: Fit the sender pill to the name and compact the notice rows

**Files:**
- Modify `main/java/me/toidicakhia/extension/tdtu/m3e/screens/M3eNoticesScreen.java` — notice rows, not news, topics or the reader.
- Run existing `test/java/me/toidicakhia/extension/tdtu/TdtuM3eLogicTest.java` — parsing, filters and read state.

**Interfaces:** Keep `private View buildNoticeRow(TdtuM3eModels.NoticeItem n)` and the existing `list.addRow(buildNoticeRow(item), v -> openNotice(item))`. Reuse `buildSmallPill(String text, int fill, int fg, boolean tabular)` unchanged. Independent of Task 1.

- [ ] **1. Establish the visual failure.** With a date present, compare a short name such as `TDTU` and a name longer than 22 characters that fits at 390 dp. Original: the short pill fills the slot and the longer name is cut before its available edge. Record the title start before and after marking an unread inbox item read.
- [ ] **2. Fix measurement, not the character limit.** Delete the `shorten(n.department, 22)` call and unused `shorten` helper. Pass the full sender to the existing single-line, end-ellipsizing pill. With a date, put the `WRAP_CONTENT` pill at the start of an uncolored `FrameLayout` with width 0 and weight 1. Give the tabular date its natural width and a 12 dp gap. Only the uncolored slot expands. Without a date, use the natural-width pill directly. Align a lone date to the end. Keep the localized important marker; move metadata onto separate lines if the date and marker would crowd out the sender at large font sizes. Skip an empty metadata row.
- [ ] **3. Align the list.** Keep the existing minimum row height and whole-row ripple. Reserve a 7 dp unread dot plus 11 dp gap inside a 12 dp start inset, using `INVISIBLE` when read; use 12 dp vertical and 16 dp end padding. Retain unread emphasis and the two-line title, limit nonblank summaries to one ellipsized line, and remove the trailing chevron. Keep the full title, sender, date and localized flags in the row description. Do not deduplicate similar items.
- [ ] **4. Run** `./gradlew :extensions:extension:testDebugUnitTest --tests 'me.toidicakhia.extension.tdtu.TdtuM3eLogicTest'`. Expect `BUILD SUCCESSFUL`; this is not proof of badge width.
- [ ] **5. Verify on Android.** A short pill ends 9 dp after its text, not at the date. A fitting name over 22 characters displays in full. At 320 dp, only overflowing names ellipsize, with the complete date visible. Check absent sender/date/summary independently and together. Verify important and unread states together at 2.0×, stable title alignment on read, full sender in TalkBack and search, reader opening, back navigation and pagination.
- [ ] **6. Commit only the notice renderer:** `fix(tdtu): size notice sender badges to content and align unread rows`.
