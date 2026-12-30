package me.toidicakhia.extension.t2s;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runtime support for the T2S "Fix text rule conflicts" patch.
 *
 * <p>T2S stores user-defined text processors in the order they are listed in
 * the database and applies them one after another, each rule matching the
 * output of the previous one. Overlapping rules therefore depend on list
 * order, and an earlier replacement can be rewritten again by a later rule.
 * This engine replaces the custom-rule pass with a deterministic single-pass
 * application:</p>
 *
 * <ul>
 *   <li>every enabled rule matches the original text of the segment;</li>
 *   <li>the most specific match wins globally: a longer match beats a shorter
 *       one even when the shorter one starts earlier, and on equal spans a
 *       literal rule beats a regex rule (remaining ties keep the earlier
 *       rule, matching the stock first-rule-wins behaviour for duplicate
 *       patterns);</li>
 *   <li>selected matches are non-overlapping and replacements are never
 *       scanned again, so replacements cannot cascade into other rules.</li>
 * </ul>
 *
 * <p>The patched container dispatcher hands over the rule container
 * (T2S's custom-rule list holder) and the mutable text object. Everything is
 * accessed through reflection so this extension stays free of compile-time
 * references to the obfuscated app classes, while the text index map is
 * maintained exactly like {@code ka4.d(String, Pattern)} does so sentence
 * position tracking keeps working.</p>
 */
public final class T2sRuleEngine {

    private static final ConcurrentHashMap<Class<?>, RuleAccess> RULE_ACCESS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, TextAccess> TEXT_ACCESS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Field> LIST_FIELDS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Method> FORWARD_METHODS = new ConcurrentHashMap<>();

    /**
     * Specificity order: longer matches first, then literal rules over regex
     * rules on the same span, then the earlier rule in the list (stock
     * first-rule-wins for duplicate patterns), then the earlier start.
     */
    private static final Comparator<Candidate> CANDIDATE_ORDER = new Comparator<Candidate>() {
        @Override
        public int compare(Candidate left, Candidate right) {
            int leftLength = left.end - left.start;
            int rightLength = right.end - right.start;
            if (leftLength != rightLength) {
                return leftLength > rightLength ? -1 : 1;
            }
            if (left.literal != right.literal) {
                return left.literal ? -1 : 1;
            }
            if (left.order != right.order) {
                return left.order < right.order ? -1 : 1;
            }
            if (left.start != right.start) {
                return left.start < right.start ? -1 : 1;
            }
            return 0;
        }
    };

    private T2sRuleEngine() {
    }

    /**
     * Patched replacement for {@code sx5.l(ja4)}: resolve custom rules in one
     * pass, or keep the stock sequential dispatch for the built-in rule
     * containers.
     */
    public static void applyContainer(Object container, Object text) {
        if (container == null || text == null) {
            return;
        }
        List<?> rules;
        try {
            Field listField = listField(container.getClass());
            if (listField == null) {
                return;
            }
            rules = (List<?>) listField.get(container);
        } catch (Throwable ignored) {
            return;
        }
        if (rules == null || rules.isEmpty()) {
            return;
        }
        Object first = null;
        for (int i = 0; i < rules.size(); i++) {
            Object rule = rules.get(i);
            if (rule != null) {
                first = rule;
                break;
            }
        }
        if (first == null) {
            return;
        }
        RuleAccess firstAccess = ruleAccess(first.getClass());
        if (firstAccess.ruleLike) {
            applyCustomRules(rules, text, first, firstAccess);
        } else {
            forwardRules(rules, text);
        }
    }

    private static void applyCustomRules(List<?> rules, Object text, Object firstRule, RuleAccess firstAccess) {
        String source;
        try {
            source = text.toString();
        } catch (Throwable ignored) {
            return;
        }
        if (source == null || source.isEmpty()) {
            return;
        }
        TextAccess textAccess = textAccess(text.getClass());
        if (textAccess == null) {
            // Unknown text implementation: keep the stock sequential behaviour.
            forwardRules(rules, text);
            return;
        }

        Class<?> firstClass = firstRule.getClass();
        ArrayList<Candidate> candidates = new ArrayList<>();
        int order = 0;
        for (int i = 0, size = rules.size(); i < size; i++) {
            Object rule = rules.get(i);
            if (rule == null) {
                order++;
                continue;
            }
            try {
                RuleAccess access = rule.getClass() == firstClass ? firstAccess : ruleAccess(rule.getClass());
                if (!access.ruleLike) {
                    order++;
                    continue;
                }
                Object data = access.ruleData.get(rule);
                if (data == null) {
                    order++;
                    continue;
                }
                int flag = ((Number) access.flag.get(data)).intValue();
                if ((flag & 1) == 0) {
                    order++;
                    continue;
                }
                Pattern pattern = (Pattern) access.pattern.get(rule);
                if (pattern == null) {
                    order++;
                    continue;
                }
                String replacement = (String) access.replace.get(data);
                if (replacement == null) {
                    replacement = "";
                }
                boolean literal = (flag & 2) == 0;
                Matcher matcher = pattern.matcher(source);
                while (matcher.find()) {
                    int start = matcher.start();
                    int end = matcher.end();
                    if (end > start) {
                        candidates.add(new Candidate(start, end, order, literal, replacement));
                    }
                }
            } catch (Throwable ignored) {
                // Ignore malformed individual rules exactly like the stock pass.
            }
            order++;
        }

        if (candidates.isEmpty()) {
            return;
        }
        Collections.sort(candidates, CANDIDATE_ORDER);
        // Pick the most specific candidates first, skipping any that overlap an
        // already selected match, then emit the selection in text order.
        TreeMap<Integer, Candidate> selected = new TreeMap<>();
        for (int i = 0, size = candidates.size(); i < size; i++) {
            Candidate candidate = candidates.get(i);
            if (overlaps(selected, candidate.start, candidate.end)) {
                continue;
            }
            selected.put(candidate.start, candidate);
        }
        if (!selected.isEmpty()) {
            ArrayList<Candidate> chosen = new ArrayList<>(selected.values());
            applyReplacements(text, source, chosen, textAccess);
        }
    }

    private static void applyReplacements(Object text, String source, List<Candidate> chosen, TextAccess access) {
        try {
            StringBuilder builder = new StringBuilder(source);
            int finalLength = source.length();
            for (int i = 0, size = chosen.size(); i < size; i++) {
                Candidate candidate = chosen.get(i);
                finalLength += candidate.replacement.length() - (candidate.end - candidate.start);
            }
            boolean unmapped = access.unmapped.getBoolean(text);
            int[] map = unmapped ? null : (int[]) access.map.get(text);
            if (map == null) {
                int length = Math.max(finalLength, source.length());
                map = new int[length];
                for (int i = 0; i < length; i++) {
                    map[i] = i;
                }
            } else if (map.length < finalLength) {
                map = Arrays.copyOf(map, finalLength);
            }
            int delta = 0;
            for (int i = 0, size = chosen.size(); i < size; i++) {
                Candidate candidate = chosen.get(i);
                int begin = candidate.start + delta;
                int end = candidate.end + delta;
                int removed = candidate.end - candidate.start;
                int inserted = candidate.replacement.length();
                int change = inserted - removed;
                int currentLength = builder.length();
                int needed = currentLength + change;
                if (needed > map.length) {
                    map = Arrays.copyOf(map, needed);
                }
                System.arraycopy(map, end, map, end + change, currentLength - end);
                for (int j = begin; j < begin + inserted; j++) {
                    map[j] = -1;
                }
                builder.replace(begin, end, candidate.replacement);
                delta += change;
            }
            access.stringBuilder.set(text, builder);
            access.usingOriginal.setBoolean(text, false);
            access.unmapped.setBoolean(text, false);
            access.map.set(text, map);
        } catch (Throwable ignored) {
        }
    }

    private static void forwardRules(List<?> rules, Object text) {
        for (int i = 0, size = rules.size(); i < size; i++) {
            Object rule = rules.get(i);
            if (rule != null) {
                forwardRule(rule, text);
            }
        }
    }

    private static void forwardRule(Object rule, Object text) {
        Class<?> ruleClass = rule.getClass();
        Method method = FORWARD_METHODS.get(ruleClass);
        try {
            if (method == null) {
                Method[] candidates = ruleClass.getMethods();
                for (int i = 0; i < candidates.length; i++) {
                    Method candidate = candidates[i];
                    Class<?>[] parameters = candidate.getParameterTypes();
                    if ("l".equals(candidate.getName()) && parameters.length == 1
                            && parameters[0].isInstance(text)) {
                        method = candidate;
                        break;
                    }
                }
                if (method == null) {
                    return;
                }
                method.setAccessible(true);
                Method existing = FORWARD_METHODS.putIfAbsent(ruleClass, method);
                if (existing != null) {
                    method = existing;
                }
            }
            method.invoke(rule, text);
        } catch (Throwable ignored) {
        }
    }

    private static Field listField(Class<?> containerClass) {
        Field field = LIST_FIELDS.get(containerClass);
        if (field != null) {
            return field;
        }
        field = findField(containerClass, "D");
        if (field == null || !List.class.isAssignableFrom(field.getType())) {
            return null;
        }
        Field existing = LIST_FIELDS.putIfAbsent(containerClass, field);
        return existing != null ? existing : field;
    }

    private static RuleAccess ruleAccess(Class<?> ruleClass) {
        RuleAccess access = RULE_ACCESS.get(ruleClass);
        if (access != null) {
            return access;
        }
        Field ruleData = findField(ruleClass, "D");
        Field pattern = findField(ruleClass, "E");
        RuleAccess created;
        if (ruleData == null || pattern == null || !Pattern.class.isAssignableFrom(pattern.getType())) {
            created = new RuleAccess(false, null, null, null, null, null);
        } else {
            Class<?> dataClass = ruleData.getType();
            Field flag = findField(dataClass, "b");
            Field match = findField(dataClass, "c");
            Field replace = findField(dataClass, "d");
            created = new RuleAccess(flag != null && match != null && replace != null,
                    ruleData, pattern, flag, match, replace);
        }
        RuleAccess existing = RULE_ACCESS.putIfAbsent(ruleClass, created);
        return existing != null ? existing : created;
    }

    private static TextAccess textAccess(Class<?> textClass) {
        TextAccess access = TEXT_ACCESS.get(textClass);
        if (access != null) {
            return access;
        }
        Field stringBuilder = findField(textClass, "G");
        Field map = findField(textClass, "H");
        Field usingOriginal = findField(textClass, "E");
        Field unmapped = findField(textClass, "F");
        TextAccess created = null;
        if (stringBuilder != null && map != null && usingOriginal != null && unmapped != null
                && StringBuilder.class.isAssignableFrom(stringBuilder.getType())
                && map.getType() == int[].class
                && usingOriginal.getType() == boolean.class
                && unmapped.getType() == boolean.class) {
            created = new TextAccess(stringBuilder, map, usingOriginal, unmapped);
        }
        if (created == null) {
            return null;
        }
        TextAccess existing = TEXT_ACCESS.putIfAbsent(textClass, created);
        return existing != null ? existing : created;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static boolean overlaps(TreeMap<Integer, Candidate> selected, int start, int end) {
        Map.Entry<Integer, Candidate> floor = selected.floorEntry(start);
        if (floor != null && floor.getValue().end > start) {
            return true;
        }
        Map.Entry<Integer, Candidate> ceiling = selected.ceilingEntry(start);
        return ceiling != null && ceiling.getKey() < end;
    }

    private static final class Candidate {
        final int start;
        final int end;
        final int order;
        final boolean literal;
        final String replacement;

        Candidate(int start, int end, int order, boolean literal, String replacement) {
            this.start = start;
            this.end = end;
            this.order = order;
            this.literal = literal;
            this.replacement = replacement;
        }
    }

    private static final class RuleAccess {
        final boolean ruleLike;
        final Field ruleData;
        final Field pattern;
        final Field flag;
        final Field match;
        final Field replace;

        RuleAccess(boolean ruleLike, Field ruleData, Field pattern, Field flag, Field match, Field replace) {
            this.ruleLike = ruleLike;
            this.ruleData = ruleData;
            this.pattern = pattern;
            this.flag = flag;
            this.match = match;
            this.replace = replace;
        }
    }

    private static final class TextAccess {
        final Field stringBuilder;
        final Field map;
        final Field usingOriginal;
        final Field unmapped;

        TextAccess(Field stringBuilder, Field map, Field usingOriginal, Field unmapped) {
            this.stringBuilder = stringBuilder;
            this.map = map;
            this.usingOriginal = usingOriginal;
            this.unmapped = unmapped;
        }
    }
}
