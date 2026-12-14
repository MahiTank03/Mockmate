package com.mockmate.resume;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/** Removes emails, phone numbers and profile links before resume text goes to the AI. */
@Component
public class ResumeTextMasker {
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+");
    private static final Pattern LINK = Pattern.compile("(?i)(?:https?://|www\\.)\\S+|(?:linkedin|github)\\.com/\\S*");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{6,}\\d");
    private static final int PHONE_MIN_DIGITS = 10;

    public String mask(String text) {
        if (text == null) {
            return "";
        }
        String result = EMAIL.matcher(text).replaceAll("[email]");
        result = LINK.matcher(result).replaceAll("[link]");
        // Only 10 or more digits count as a phone number, so a range like "2023 - 2027" is kept.
        return PHONE.matcher(result).replaceAll(match ->
                digits(match.group()) >= PHONE_MIN_DIGITS ? "[phone]" : Matcher.quoteReplacement(match.group()));
    }

    private static long digits(String s) {
        return s.chars().filter(Character::isDigit).count();
    }
}