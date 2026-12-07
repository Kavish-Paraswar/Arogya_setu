"""Deterministic emergency red-flag screen for symptom text.

This is a conservative safety net, not a diagnostic classifier. It runs whether or not Gemini is
available, and a match always forces EMERGENCY urgency. A minimal mirror of these lists lives in
backend-springboot/src/main/java/com/arogya/rural/service/RedFlagScreen.java (used when this AI
service is unreachable). Keep the two in sync when you add phrases.
"""
import re
import unicodedata

# Phrases are matched after normalisation (see normalize). Latin phrases match on word boundaries;
# Devanagari phrases match as substrings, because Indic words take suffixes and combining marks.
RED_FLAG_PHRASES: dict[str, list[str]] = {
    "chest_pain": [
        "chest pain", "pain in chest", "pain in my chest", "chest tightness", "tightness in chest",
        "tightness in my chest", "crushing chest", "heart attack",
        "seene me dard", "seene mein dard", "sine me dard", "chhati me dard", "chhati mein dard",
        "chati me dard", "chati mein dard",
        "सीने में दर्द", "छाती में दर्द", "सीने में जकड़न", "दिल का दौरा",
        "छातीत दुख", "छातीत वेदना", "छातीत कळ", "हृदयविकाराचा झटका",
    ],
    "breathing": [
        "can't breathe", "cant breathe", "cannot breathe", "can not breathe", "unable to breathe",
        "difficulty breathing", "difficulty in breathing", "trouble breathing", "shortness of breath",
        "short of breath", "breathless", "gasping", "choking", "blue lips", "lips turning blue",
        "throat swelling", "throat is closing", "swelling of throat",
        "saans nahi", "sans nahi", "saans lene me", "saans lene mein", "saans phool", "sans phool",
        "dam ghut",
        "सांस नहीं", "सांस लेने में", "सांस फूल", "दम घुट",
        "श्वास घेता येत नाही", "श्वास घेण्यास त्रास", "धाप लाग", "श्वास कोंड",
    ],
    "unconscious": [
        "unconscious", "passed out", "fainted", "fainting", "not responding", "unresponsive",
        "collapsed", "behosh", "hosh nahi",
        "बेहोश", "होश नहीं", "बेशुद्ध", "शुद्ध हरपल",
    ],
    "seizure": [
        "seizure", "seizures", "convulsion", "convulsions", "having fits", "epileptic fit",
        "mirgi", "daura pad", "jhatke aa",
        "दौरा पड़", "दौरे पड़", "मिर्गी", "झटके आ", "फेफरे", "आकडी", "झटके येत",
    ],
    "severe_bleeding": [
        "heavy bleeding", "severe bleeding", "bleeding heavily", "bleeding a lot", "won't stop bleeding",
        "wont stop bleeding", "bleeding won't stop", "bleeding not stopping", "vomiting blood",
        "coughing up blood", "coughing blood", "blood in vomit",
        "bahut khoon", "khoon nahi ruk", "khoon ki ulti",
        "बहुत खून", "ज्यादा खून", "खून नहीं रुक", "खून की उल्टी", "खून की उलटी",
        "खूप रक्तस्राव", "जास्त रक्तस्राव", "रक्त थांबत नाही", "रक्ताची उलटी",
    ],
    "stroke": [
        "face drooping", "drooping face", "face is drooping", "slurred speech", "sudden weakness",
        "one side of body", "one side of the body", "one-sided weakness", "paralysis", "paralysed",
        "paralyzed", "stroke",
        "lakwa", "laqwa", "muh tedha", "munh tedha",
        "लकवा", "मुंह टेढ़ा", "एक तरफ कमजोरी", "अर्धांगवायू", "तोंड वाकड",
    ],
    "severe_burn": [
        "severe burn", "severe burns", "badly burned", "badly burnt", "burned badly", "burnt badly",
        "electric shock", "current laga",
        "बुरी तरह जल", "करंट लग", "गंभीर भाज", "खूप भाजल", "शॉक लाग",
    ],
    "poisoning": [
        # Deliberately not plain "poisoning", so ordinary "food poisoning" is not escalated.
        "drank poison", "swallowed poison", "took poison", "ate poison", "consumed poison", "rat poison",
        "poisoned", "overdose", "pesticide", "insecticide",
        "zehar", "jahar", "keetnashak",
        "जहर", "कीटनाशक", "विषबाधा", "विष प्या", "विष घेत", "कीटकनाशक",
    ],
    "bite_or_sting": [
        "snake bite", "snakebite", "bitten by a snake", "snake bit", "scorpion sting", "scorpion bite",
        "saanp ne kaat", "saap ne kaat", "sanp ne kaat", "bichhu",
        "सांप ने काट", "सांप काट", "बिच्छू", "साप चाव", "सर्पदंश", "विंचू चाव", "विंचू डंख",
    ],
    "self_harm": [
        "suicide", "suicidal", "kill myself", "end my life", "want to die", "self harm", "self-harm",
        "khudkushi", "aatmahatya", "atmahatya", "marna chahta", "marna chahti",
        "आत्महत्या", "मरना चाहता", "मरना चाहती", "जान दे", "जीव द्याव", "मरायचे आहे", "मरावेसे वाट",
    ],
}

# Combination rules: every group must have at least one match.
RED_FLAG_COMBINATIONS: dict[str, list[list[str]]] = {
    # Catches "सीने में तेज दर्द" and similar, where a word sits between "chest" and "pain".
    "chest_pain_indic": [
        ["सीने", "छाती", "छातीत", "seene", "seena", "chhati", "chati"],
        ["दर्द", "दुख", "वेदना", "कळ", "जकड़न", "dard"],
    ],
    "pregnancy_bleeding": [
        ["pregnant", "pregnancy", "garbhvati", "गर्भवती", "गर्भावस्था", "प्रेगनेंसी", "गरोदर"],
        ["bleeding", "bleed", "khoon", "खून", "रक्तस्राव", "रक्त"],
    ],
    "infant_high_fever": [
        ["baby", "infant", "newborn", "month old", "months old", "shishu", "navjat",
         "शिशु", "नवजात", "बाळ", "नवजात बाळ"],
        ["high fever", "very high fever", "tez bukhar", "tej bukhar",
         "तेज बुखार", "बहुत बुखार", "तीव्र ताप", "जास्त ताप", "खूप ताप"],
    ],
}

_DEVANAGARI = re.compile(r"[ऀ-ॿ]")
_LATIN_PATTERN_CACHE: dict[str, re.Pattern[str]] = {}


def normalize(text: str) -> str:
    """Casefold, unify apostrophes, drop nukta and treat chandrabindu as anusvara, collapse whitespace."""
    value = unicodedata.normalize("NFC", text or "")
    value = value.replace("’", "'").replace("‘", "'")
    value = value.replace("़", "").replace("ँ", "ं")
    return " ".join(value.casefold().split())


def _phrase_matches(phrase: str, text: str) -> bool:
    needle = normalize(phrase)
    if _DEVANAGARI.search(needle):
        return needle in text
    pattern = _LATIN_PATTERN_CACHE.get(needle)
    if pattern is None:
        pattern = re.compile(r"(?<![a-z])" + re.escape(needle) + r"(?![a-z])")
        _LATIN_PATTERN_CACHE[needle] = pattern
    return pattern.search(text) is not None


def detect_red_flags(text: str) -> list[str]:
    """Return the red-flag categories found in the text, in a stable order. Empty means none."""
    normalized = normalize(text)
    if not normalized:
        return []
    found = [category for category, phrases in RED_FLAG_PHRASES.items()
             if any(_phrase_matches(phrase, normalized) for phrase in phrases)]
    for category, groups in RED_FLAG_COMBINATIONS.items():
        if all(any(_phrase_matches(phrase, normalized) for phrase in group) for group in groups):
            found.append(category)
    return found


EMERGENCY_RECOMMENDATION = {
    "en": "Seek emergency care now. Call 108 for an ambulance or go to the nearest hospital. Do not wait for an appointment.",
    "hi": "तुरंत आपातकालीन चिकित्सा सहायता लें। एम्बुलेंस के लिए 108 पर कॉल करें या नज़दीकी अस्पताल जाएँ। अपॉइंटमेंट का इंतज़ार न करें।",
    "mr": "त्वरित आपत्कालीन वैद्यकीय मदत घ्या. रुग्णवाहिकेसाठी 108 वर कॉल करा किंवा जवळच्या रुग्णालयात जा. अपॉइंटमेंटची वाट पाहू नका.",
}

EMERGENCY_REASON = {
    "en": "Your description includes emergency warning signs.",
    "hi": "आपके बताए लक्षणों में आपातकालीन चेतावनी संकेत हैं।",
    "mr": "तुम्ही सांगितलेल्या लक्षणांमध्ये आपत्कालीन धोक्याची लक्षणे आहेत.",
}
