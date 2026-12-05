package com.arogya.rural.voice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.Map;

/** Human review of translations/audio is required before live use. No clinical text is spoken. */
@Component
public class VoicePrompts {
    private final Map<String,String> audio;
    private static final Map<String,Map<String,String>> TEXT=Map.of(
        "en",Map.of(
            "open","This is Arogya Rural's automated assistant. If you requested clinic reminders, press 1. For a wrong number press 0. To stop calls press 9.",
            "appointment","This is your appointment reminder. Press 1 to confirm attendance, 2 to request rescheduling, 3 for a staff callback, 4 to repeat, or 9 to stop calls.",
            "followup","Your doctor has requested a follow-up. Press 1 to acknowledge, 2 to request scheduling assistance, 3 for a staff callback, 4 to repeat, or 9 to stop calls.",
            "leave","Your clinic visit schedule has changed. Press 1 to acknowledge, 2 to request rescheduling, 3 for a staff callback, 4 to repeat, or 9 to stop calls.",
            "requested","Your request has been sent to the clinic. No appointment has been changed. Goodbye.",
            "ack","Thank you. Your response has been recorded. Goodbye.",
            "stop","Calls to this number have been stopped. Goodbye.",
            "end","This call has ended. Please contact the clinic if you need assistance.",
            "failed","We could not understand your response. Please contact the clinic. Goodbye."),
        "hi",Map.of(
            "open","नमस्कार, यह आरोग्य रूरल की स्वचालित कॉल है। यदि आपने क्लिनिक के रिमाइंडर माँगे हैं तो 1 दबाएँ। गलत नंबर के लिए 0 और कॉल बंद करने के लिए 9 दबाएँ।",
            "appointment","यह आपके अपॉइंटमेंट का रिमाइंडर है। आने की पुष्टि के लिए 1, समय बदलने का अनुरोध करने के लिए 2, वापस कॉल के लिए 3, दोबारा सुनने के लिए 4 और कॉल बंद करने के लिए 9 दबाएँ।",
            "followup","आपके डॉक्टर ने फॉलो-अप के लिए कहा है। जानकारी मिलने की पुष्टि के लिए 1, समय तय करने में सहायता के लिए 2, वापस कॉल के लिए 3, दोबारा सुनने के लिए 4 और कॉल बंद करने के लिए 9 दबाएँ।",
            "leave","आपके क्लिनिक की मुलाकात का समय बदल गया है। जानकारी मिलने की पुष्टि के लिए 1, नया समय माँगने के लिए 2, वापस कॉल के लिए 3, दोबारा सुनने के लिए 4 और कॉल बंद करने के लिए 9 दबाएँ।",
            "requested","आपका अनुरोध क्लिनिक को भेज दिया गया है। अपॉइंटमेंट अभी बदला नहीं गया है। धन्यवाद।",
            "ack","धन्यवाद। आपका उत्तर दर्ज कर लिया गया है।",
            "stop","इस नंबर पर कॉल बंद कर दी गई हैं। धन्यवाद।",
            "end","यह कॉल समाप्त हो गई है। सहायता के लिए क्लिनिक से संपर्क करें।",
            "failed","हम आपका उत्तर समझ नहीं पाए। कृपया क्लिनिक से संपर्क करें।"),
        "mr",Map.of(
            "open","नमस्कार, हा आरोग्य रूरलचा स्वयंचलित कॉल आहे. तुम्ही क्लिनिकची स्मरणपत्रे मागितली असल्यास 1 दाबा. चुकीच्या क्रमांकासाठी 0 आणि कॉल बंद करण्यासाठी 9 दाबा.",
            "appointment","हे तुमच्या अपॉइंटमेंटचे स्मरणपत्र आहे. येण्याची खात्री देण्यासाठी 1, वेळ बदलण्याची विनंती करण्यासाठी 2, परत कॉलसाठी 3, पुन्हा ऐकण्यासाठी 4 आणि कॉल बंद करण्यासाठी 9 दाबा.",
            "followup","तुमच्या डॉक्टरांनी फॉलो-अप सांगितला आहे. माहिती मिळाल्याची खात्री देण्यासाठी 1, वेळ ठरवण्यासाठी मदत हवी असल्यास 2, परत कॉलसाठी 3, पुन्हा ऐकण्यासाठी 4 आणि कॉल बंद करण्यासाठी 9 दाबा.",
            "leave","तुमच्या क्लिनिकच्या भेटीचे वेळापत्रक बदलले आहे. माहिती मिळाल्याची खात्री देण्यासाठी 1, नवीन वेळ मागण्यासाठी 2, परत कॉलसाठी 3, पुन्हा ऐकण्यासाठी 4 आणि कॉल बंद करण्यासाठी 9 दाबा.",
            "requested","तुमची विनंती क्लिनिकला पाठवली आहे. अपॉइंटमेंट अद्याप बदललेली नाही. धन्यवाद.",
            "ack","धन्यवाद. तुमचे उत्तर नोंदवले आहे.",
            "stop","या क्रमांकावर कॉल बंद केले आहेत. धन्यवाद.",
            "end","हा कॉल संपला आहे. मदतीसाठी क्लिनिकशी संपर्क साधा.",
            "failed","तुमचे उत्तर समजले नाही. कृपया क्लिनिकशी संपर्क साधा.")
    );
    public VoicePrompts(@Value("${VOICE_APPROVED_AUDIO_HI:}") String hi,@Value("${VOICE_APPROVED_AUDIO_MR:}") String mr) {
        audio=Map.of("hi",validated(hi),"mr",validated(mr));
    }
    private String validated(String value) {
        if(value.isBlank()) return "";
        URI u=URI.create(value);
        if(!"https".equals(u.getScheme()) || u.getHost()==null || u.getUserInfo()!=null || u.getQuery()!=null || u.getFragment()!=null)
            throw new IllegalStateException("Approved audio must be a configured HTTPS directory");
        return value.replaceAll("/+$", "");
    }
    public boolean supported(String language) {return "en".equals(language) || !audio.getOrDefault(language,"").isBlank();}
    public Map<String,String> preview(String language) {return TEXT.getOrDefault(language,TEXT.get("en"));}
    public String prompt(String language,String key) {
        if(!TEXT.containsKey(language) || !TEXT.get(language).containsKey(key)) throw new IllegalArgumentException("Unknown prompt");
        if("en".equals(language)) return "<Say language=\"en-US\">"+escape(TEXT.get(language).get(key))+"</Say>";
        if(!supported(language)) return ""; // Never silently speak another language.
        return "<Play>"+escape(audio.get(language)+"/"+key+".mp3")+"</Play>";
    }
    public String close(String language,String key) {return "<Response>"+prompt(language,key)+"<Hangup/></Response>";}
    public static String escape(String s) {return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
}
