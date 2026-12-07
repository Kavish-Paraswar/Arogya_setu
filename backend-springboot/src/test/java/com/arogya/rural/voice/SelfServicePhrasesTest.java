package com.arogya.rural.voice;

import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.regex.*;
import static org.assertj.core.api.Assertions.*;

class SelfServicePhrasesTest {
    @SuppressWarnings("unchecked")
    private static Map<String,Map<String,String>> table() throws Exception {
        Field f=SelfServicePhrases.class.getDeclaredField("TEXT");f.setAccessible(true);
        return (Map<String,Map<String,String>>)f.get(null);
    }
    private static Set<String> placeholders(String s) {
        Set<String> out=new TreeSet<>();Matcher m=Pattern.compile("[{][0-9][}]").matcher(s);while(m.find())out.add(m.group());return out;
    }
    @Test void everyLanguageHasEveryPhraseWithSamePlaceholders() throws Exception {
        var t=table();var keys=t.get("en").keySet();
        for(String lang:List.of("hi","mr")) {
            assertThat(t.get(lang).keySet()).as(lang).isEqualTo(keys);
            for(String k:keys) assertThat(placeholders(t.get(lang).get(k))).as(lang+":"+k).isEqualTo(placeholders(t.get("en").get(k)));
        }
    }
    @Test void hindiAndMarathiTextIsNotEnglish() throws Exception {
        var t=table();
        for(String lang:List.of("hi","mr")) for(var e:t.get(lang).entrySet())
            assertThat(e.getValue()).as(lang+":"+e.getKey()).containsPattern("[\u0900-\u097F]");
    }
    @Test void sayTagsUseNeuralVoicesAndPausesBecomeBreaks() {
        var s=new VoiceSettings();
        assertThat(SelfServicePhrases.say("hi",s,"x|y")).isEqualTo("<Say voice=\"Polly.Kajal-Neural\" language=\"hi-IN\">x<break time=\"350ms\"/>y</Say>");
        assertThat(SelfServicePhrases.say("mr",s,"x")).isEqualTo("<Say voice=\"Google.mr-IN-Wavenet-A\" language=\"mr-IN\">x</Say>");
        assertThat(SelfServicePhrases.say("en",s,"a & b <c>")).isEqualTo("<Say voice=\"Polly.Kajal-Neural\" language=\"en-IN\">a &amp; b &lt;c&gt;</Say>");
        s.setSelfServiceVoiceMr("Google.mr-IN-Standard-A");
        assertThat(SelfServicePhrases.sayOpen("mr",s)).contains("Google.mr-IN-Standard-A");
    }
    @Test void patientDataCannotInjectPausesOrMarkup() {
        String t=SelfServicePhrases.text("en","welcome","Ra|j<x>");
        assertThat(t).contains("Ra j<x>");
        assertThat(SelfServicePhrases.say("en",new VoiceSettings(),t)).contains("Ra j&lt;x&gt;").doesNotContain("<x>");
    }
    @Test void portalTextHasNoPauseMarkers() {
        assertThat(SelfServicePhrases.plain(SelfServicePhrases.text("en","menu"))).doesNotContain("|").startsWith("Main menu. For your medical history, press 1.");
    }
    @Test void hangupUsesLanguageVoice() {
        assertThat(SelfServicePhrases.hangup("en",new VoiceSettings(),"goodbye")).startsWith("<Response><Say voice=\"Polly.Kajal-Neural\" language=\"en-IN\">").endsWith("<Hangup/></Response>");
        assertThat(SelfServicePhrases.hangup("hi",new VoiceSettings(),"goodbye")).contains("धन्यवाद").contains("hi-IN");
    }
    @Test void datesTimesAndStatusLocalized() {
        var d=LocalDate.of(2027,2,4);
        assertThat(SelfServicePhrases.date("en",d)).isEqualTo("4 February 2027");
        assertThat(SelfServicePhrases.date("hi",d)).contains("2027").containsPattern("[ऀ-ॿ]");
        assertThat(SelfServicePhrases.date("mr",d)).contains("2027").containsPattern("[ऀ-ॿ]");
        assertThat(SelfServicePhrases.time("en",LocalTime.of(14,30))).isEqualToIgnoringCase("2:30 PM");
        assertThat(SelfServicePhrases.time("mr",LocalTime.of(9,5))).isEqualTo("9:05");
        assertThat(SelfServicePhrases.status("hi","BOOKED")).isEqualTo("बुक है");
        assertThat(SelfServicePhrases.status("en","BOOKED")).isEqualTo("booked");
        assertThat(SelfServicePhrases.text("mr","option",2,"X")).isEqualTo("X साठी 2 दाबा.| ");
    }
    @Test void unknownLanguageFallsBackToEnglishOnlyForTextNotSupport() {
        assertThat(SelfServicePhrases.supports("ta")).isFalse();
        assertThat(SelfServicePhrases.supports(null)).isFalse();
    }
}
