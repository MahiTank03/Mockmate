package com.mockmate.study;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hides personal details in text. It is best effort: the researcher must skim the result.
 * Emails, links, phone numbers and handles are found by pattern. Names, college words and
 * extra private terms are hidden wherever they appear as whole words.
 */
final class Anonymizer {
    record Term(String text, String label) {}

    record Result(String text, int replacements) {}

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern LINK = Pattern.compile(
            "(?i)(?:https?://|www\\.)\\S+|\\b(?:github|gitlab|linkedin|twitter|instagram)\\.com\\S*");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{6,}\\d");
    private static final Pattern HANDLE = Pattern.compile("(?<![\\w@])@\\w{3,}");
    private static final Set<String> GENERIC = Set.of("institute", "technology", "university", "college",
            "engineering", "school", "science", "sciences", "department", "academy", "polytechnic", "the", "and",
            "for", "mr", "mrs", "ms", "dr");

    private Anonymizer() {}

    static Result redact(String text, List<Term> terms) {
        if (text == null || text.isEmpty()) {
            return new Result("", 0);
        }
        int[] count = {0};
        String out = replace(text, EMAIL, "[email]", count);
        out = replace(out, LINK, "[link]", count);
        out = replacePhones(out, count);
        out = replace(out, HANDLE, "[handle]", count);

        List<Term> longestFirst = new ArrayList<>(terms);
        longestFirst.sort(Comparator.comparingInt((Term t) -> t.text().length()).reversed());
        for (Term term : longestFirst) {
            Pattern whole = Pattern.compile(
                    "(?<![A-Za-z0-9])" + Pattern.quote(term.text()) + "(?![A-Za-z0-9])", Pattern.CASE_INSENSITIVE);
            out = replace(out, whole, "[" + term.label() + "]", count);
        }
        return new Result(out, count[0]);
    }

    /** The terms to hide for one student: the name and its parts, the email name, the college and its words, and extras. */
    static List<Term> termsFor(String displayName, String email, String college, List<String> extra) {
        Map<String, Term> found = new LinkedHashMap<>();
        add(found, displayName, "name");
        if (displayName != null) {
            for (String part : displayName.split("[^\\p{L}]+")) {
                addWord(found, part, "name", 3);
            }
        }
        if (email != null && email.contains("@")) {
            add(found, email.substring(0, email.indexOf('@')), "name");
        }
        add(found, college, "college");
        if (college != null) {
            for (String part : college.split("[^\\p{L}0-9]+")) {
                addWord(found, part, "college", 4);
            }
        }
        if (extra != null) {
            extra.forEach(e -> add(found, e, "private"));
        }
        return List.copyOf(found.values());
    }

    private static void add(Map<String, Term> found, String text, String label) {
        if (text == null) {
            return;
        }
        String t = text.strip();
        if (t.length() >= 3) {
            found.putIfAbsent(t.toLowerCase(Locale.ROOT), new Term(t, label));
        }
    }

    private static void addWord(Map<String, Term> found, String part, String label, int minLength) {
        if (part.length() >= minLength && !GENERIC.contains(part.toLowerCase(Locale.ROOT))) {
            add(found, part, label);
        }
    }

    private static String replace(String text, Pattern pattern, String with, int[] count) {
        Matcher m = pattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            count[0]++;
            m.appendReplacement(sb, Matcher.quoteReplacement(with));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Only a run of at least 8 digits counts as a phone number, so "3 services in 2025" stays. */
    private static String replacePhones(String text, int[] count) {
        Matcher m = PHONE.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            long digits = m.group().chars().filter(Character::isDigit).count();
            if (digits >= 8) {
                count[0]++;
                m.appendReplacement(sb, "[phone]");
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }
}