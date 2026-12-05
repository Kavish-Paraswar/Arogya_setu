// Operational vocabulary only. Never machine-translate clinical notes or staff messages here.
const terms = {
  PENDING: ['प्रतीक्षारत', 'प्रलंबित'], SCHEDULED: ['निर्धारित', 'नियोजित'], CLAIMED: ['कार्य आरक्षित', 'कार्य राखीव'],
  DISPATCHING: ['कॉल शुरू हो रही है', 'कॉल सुरू होत आहे'], IN_PROGRESS: ['जारी', 'सुरू आहे'],
  RETRY_SCHEDULED: ['दोबारा प्रयास निर्धारित', 'पुन्हा प्रयत्न नियोजित'], DISPATCH_UNKNOWN: ['कॉल की स्थिति अनिश्चित', 'कॉलची स्थिती अनिश्चित'],
  DISPATCH_TIMEOUT: ['कॉल अनुरोध की समय सीमा समाप्त', 'कॉल विनंतीची वेळ संपली'],
  SUCCEEDED: ['उत्तर दर्ज हुआ', 'उत्तर नोंदवले'], SKIPPED: ['छोड़ा गया', 'वगळले'], EXPIRED: ['समय सीमा समाप्त', 'मुदत संपली'],
  EXHAUSTED: ['प्रयास सीमा पूरी', 'प्रयत्नांची मर्यादा गाठली'], CANCELLED: ['रद्द', 'रद्द'], COMPLETED: ['पूर्ण', 'पूर्ण'],
  CREATED: ['बनाया गया', 'तयार केले'], QUEUED: ['कतार में', 'रांगेत'], INITIATED: ['शुरू', 'सुरू'], RINGING: ['घंटी बज रही है', 'रिंग वाजत आहे'],
  ANSWERED: ['कॉल उठाई गई', 'कॉल उचलला'], BUSY: ['व्यस्त', 'व्यस्त'], NO_ANSWER: ['कॉल नहीं उठाई गई', 'कॉल उचलला नाही'], FAILED: ['विफल', 'अयशस्वी'],
  NO_RESPONSE: ['उत्तर दर्ज नहीं', 'उत्तर नोंदलेले नाही'], ATTENDANCE_CONFIRMED: ['आने की पुष्टि', 'उपस्थितीची पुष्टी'],
  FOLLOW_UP_ACKNOWLEDGED: ['फॉलो-अप की सूचना मिली', 'फॉलो-अपची माहिती मिळाली'], CALLBACK_REQUESTED: ['कॉलबैक का अनुरोध', 'कॉलबॅकची विनंती'],
  RESCHEDULE_REQUESTED: ['समय बदलने का अनुरोध', 'वेळ बदलण्याची विनंती'], WRONG_PERSON: ['गलत व्यक्ति', 'चुकीची व्यक्ती'],
  OPTED_OUT: ['कॉल की सहमति वापस ली', 'कॉलची संमती मागे घेतली'], AMBIGUOUS_RESPONSE: ['उत्तर स्पष्ट नहीं', 'उत्तर अस्पष्ट'],
  OPEN: ['खुला अनुरोध', 'खुली विनंती'], ASSIGNED: ['सौंपा गया', 'सोपवले'], RESOLVED: ['हल किया गया', 'निराकरण झाले'], CONTACTED: ['संपर्क किया गया', 'संपर्क साधला'],
  APPOINTMENT_REMINDER: ['अपॉइंटमेंट अनुस्मारक', 'अपॉइंटमेंट स्मरणपत्र'], FOLLOW_UP_REMINDER: ['फॉलो-अप अनुस्मारक', 'फॉलो-अप स्मरणपत्र'],
  DOCTOR_LEAVE_NOTIFICATION: ['डॉक्टर की अनुपस्थिति सूचना', 'डॉक्टरांच्या रजेची सूचना'],
  NO_CONSENT: ['कॉल की सहमति नहीं', 'कॉलची संमती नाही'], UNVERIFIED_CONTACT: ['संपर्क सत्यापित नहीं', 'संपर्क पडताळलेला नाही'],
  CONTACT_CHANGED: ['संपर्क बदला', 'संपर्क बदलला'], NUMBER_SUPPRESSED: ['नंबर पर कॉल बंद', 'नंबरवर कॉल बंद'], PATIENT_INACTIVE: ['रोगी खाता निष्क्रिय', 'रुग्ण खाते निष्क्रिय'],
  MODE_CHANGED: ['प्रदाता मोड बदला', 'प्रदाता मोड बदलला'], STALE_APPOINTMENT: ['अपॉइंटमेंट बदल गया', 'अपॉइंटमेंट बदलली'],
  APPOINTMENT_CHANGED: ['अपॉइंटमेंट बदला', 'अपॉइंटमेंट बदलली'], APPOINTMENT_NOT_BOOKED: ['अपॉइंटमेंट बुक नहीं', 'अपॉइंटमेंट बुक नाही'],
  FOLLOWUP_CLOSED: ['फॉलो-अप बंद', 'फॉलो-अप बंद'], FOLLOWUP_COMPLETED: ['फॉलो-अप पूर्ण', 'फॉलो-अप पूर्ण'], FOLLOWUP_CANCELLED: ['फॉलो-अप रद्द', 'फॉलो-अप रद्द'],
  USER_CANCELLED: ['उपयोगकर्ता ने रद्द किया', 'वापरकर्त्याने रद्द केले'], NO_CALLING_WINDOW: ['उपयुक्त कॉल समय नहीं', 'योग्य कॉल वेळ नाही'],
  LANGUAGE_UNAVAILABLE: ['भाषा उपलब्ध नहीं', 'भाषा उपलब्ध नाही'], PROVIDER_RECONCILIATION_REQUIRED: ['प्रदाता स्थिति जाँच आवश्यक', 'प्रदात्याची स्थिती तपासणे आवश्यक'],
  CALL_NO_LONGER_ELIGIBLE: ['कॉल अब पात्र नहीं', 'कॉल आता पात्र नाही'], SIMULATION_TIMED_OUT: ['सिमुलेशन की समय सीमा समाप्त', 'सिम्युलेशनची वेळ संपली'],
  DISPATCH_RECHECK_FAILED: ['कॉल से पहले जाँच असफल', 'कॉलपूर्व तपासणी अयशस्वी']
};
export function voiceTerm(value, language = 'en') {
  if (language === 'hi' || language === 'mr') return terms[value]?.[language === 'hi' ? 0 : 1] || `${language === 'hi' ? 'अन्य स्थिति' : 'इतर स्थिती'} (${value || '—'})`;
  return String(value || '').replaceAll('_', ' ').toLowerCase();
}
export const translatedVoiceTerms = Object.keys(terms);
