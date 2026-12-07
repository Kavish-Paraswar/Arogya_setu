package com.arogya.rural.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Minimal deterministic emergency screen used when the AI service is unreachable.
 *
 * <p>This mirrors a subset of ai-service/app/services/red_flags.py. The Python list is the
 * primary, larger list; keep the two in sync when you add phrases. A match only ever raises
 * urgency to EMERGENCY. It is a safety net, not a diagnostic classifier.</p>
 */
final class RedFlagScreen {

    private static final List<String> PHRASES = List.of(
            // chest pain
            "chest pain", "pain in chest", "pain in my chest", "chest tightness", "heart attack",
            "seene me dard", "seene mein dard", "chhati me dard", "chhati mein dard",
            "सीने में दर्द", "सीने में तेज दर्द", "छाती में दर्द", "छाती में तेज दर्द", "दिल का दौरा",
            "छातीत दुख", "छातीत वेदना", "छातीत तीव्र वेदना",
            // breathing
            "can't breathe", "cant breathe", "cannot breathe", "unable to breathe", "difficulty breathing",
            "trouble breathing", "shortness of breath", "short of breath", "breathless", "gasping", "choking",
            "blue lips", "saans nahi", "सांस नहीं", "सांस लेने में", "दम घुट", "श्वास घेता येत नाही",
            "श्वास घेण्यास त्रास",
            // unconscious
            "unconscious", "passed out", "fainted", "unresponsive", "collapsed", "behosh",
            "बेहोश", "बेशुद्ध",
            // seizure
            "seizure", "seizures", "convulsion", "convulsions", "mirgi", "दौरा पड़", "मिर्गी", "झटके येत",
            // severe bleeding
            "heavy bleeding", "severe bleeding", "bleeding heavily", "vomiting blood", "coughing up blood",
            "खून नहीं रुक", "खून की उल्टी", "जास्त रक्तस्राव", "खूप रक्तस्राव",
            // stroke
            "face drooping", "slurred speech", "sudden weakness", "paralysis", "paralysed", "paralyzed",
            "stroke", "lakwa", "लकवा", "अर्धांगवायू",
            // poisoning, bites, burns
            "drank poison", "swallowed poison", "poisoned", "overdose", "pesticide", "insecticide",
            "जहर", "विषबाधा", "snake bite", "snakebite", "सांप ने काट", "साप चाव", "सर्पदंश",
            "severe burn", "electric shock",
            // self harm
            "suicide", "suicidal", "kill myself", "end my life", "want to die", "आत्महत्या"
    );

    private static final Pattern DEVANAGARI = Pattern.compile("[\\u0900-\\u097F]");
    private static final List<Matcher> MATCHERS = PHRASES.stream().map(Matcher::of).toList();

    private RedFlagScreen() {
    }

    static boolean matches(String text) {
        String normalized = normalize(text);
        if (normalized.isEmpty()) {
            return false;
        }
        return MATCHERS.stream().anyMatch(matcher -> matcher.test(normalized));
    }

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String value = Normalizer.normalize(text, Normalizer.Form.NFC)
                .replace('’', '\'')
                .replace('‘', '\'')
                .replace("़", "")
                .replace('ँ', 'ं')
                .toLowerCase(Locale.ROOT);
        return String.join(" ", value.trim().split("\\s+"));
    }

    private record Matcher(String needle, Pattern latinPattern) {
        static Matcher of(String phrase) {
            String needle = normalize(phrase);
            if (DEVANAGARI.matcher(needle).find()) {
                return new Matcher(needle, null);
            }
            return new Matcher(needle, Pattern.compile("(?<![a-z])" + Pattern.quote(needle) + "(?![a-z])"));
        }

        boolean test(String text) {
            return latinPattern == null ? text.contains(needle) : latinPattern.matcher(text).find();
        }
    }
}
