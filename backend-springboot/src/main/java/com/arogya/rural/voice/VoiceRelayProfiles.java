package com.arogya.rural.voice;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.*;

/** Operator-reviewed speech profiles. Configuration is capability opt-in, not evidence of speech accuracy. */
@Component
public class VoiceRelayProfiles {
    private final Map<String,Map<String,String>> profiles;
    public VoiceRelayProfiles(@Value("${VOICE_RELAY_LANGUAGE_CONFIG:{}}") String json,ObjectMapper mapper) {
        try { profiles=mapper.readValue(json,new TypeReference<>() {}); }
        catch(Exception e) {throw new IllegalStateException("Invalid relay language configuration");}
        for(var entry:profiles.entrySet()) {
            var p=entry.getValue();
            if(!Set.of("en","hi","mr").contains(entry.getKey()) || p==null
                    || !p.keySet().equals(Set.of("language","ttsProvider","voice","transcriptionProvider","speechModel"))
                    || p.values().stream().anyMatch(v->v==null || v.isBlank() || v.length()>100)
                    || !p.get("language").matches(entry.getKey()+"-[A-Z]{2}")
                    || !Set.of("Google","Amazon","ElevenLabs").contains(p.get("ttsProvider"))
                    || !Set.of("Google","Deepgram").contains(p.get("transcriptionProvider")))
                throw new IllegalStateException("Relay profile needs a complete reviewed provider/voice/model configuration");
        }
    }
    public boolean supports(String language) {return "en".equals(language) || profiles.containsKey(language);}
    public String attributes(String language) {
        var p=profiles.get(language);
        if(p==null) {if("en".equals(language)) return " language=\"en-US\"";throw new IllegalArgumentException("Unsupported relay language");}
        var output=new StringBuilder();
        for(String key:List.of("language","ttsProvider","voice","transcriptionProvider","speechModel")) output.append(' ').append(key).append("=\"").append(VoicePrompts.escape(p.get(key))).append('"');
        return output.toString();
    }
    public String welcome(String language) {return switch(language) {
        case "hi" -> "मैं अपॉइंटमेंट और क्लिनिक कॉलबैक में मदद कर सकता हूँ। आप क्या करना चाहेंगे?";
        case "mr" -> "मी अपॉइंटमेंट आणि क्लिनिक कॉलबॅकसाठी मदत करू शकतो. तुम्हाला काय करायचे आहे?";
        default -> "I can help with appointment reminders and staff callbacks. How can I help?";
    };}
}
