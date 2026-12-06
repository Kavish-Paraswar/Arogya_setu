import React, { useEffect, useMemo, useState } from 'react';
import SectionCard from './SectionCard';
import api from '../api/client';

const button = 'rounded-lg border border-brand-200 px-4 py-2 font-semibold text-brand-800 disabled:opacity-50';
const primary = 'rounded-xl bg-brand-600 px-6 py-3 text-lg font-semibold text-white shadow-sm transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:bg-slate-300';
const LANGS = [['en', 'English'], ['hi', 'हिन्दी'], ['mr', 'मराठी']];

const COPY = {
  en: {
    intro: 'Get a phone call and use your keypad to hear your medical history, book a village appointment, check doctor visits or ask our staff to call you back.',
    callIn: 'Call language', notes: 'Doctor-written notes and names are read as recorded.',
    demo: 'Demo mode: no telephone call will be placed.', live: 'We will call your saved number', ending: 'ending in',
    notReady: 'To request a call, save your phone number and give consent in Communication Preferences below. Calling must also be switched on by the clinic.',
    wait: 'Please wait…', cancel: 'Cancel this call', yourCode: 'Your one-time code', codeHelp: 'Enter this code on your phone keypad when the call asks for it.',
    expires: 'Expires in', keepOpen: 'Keep this page open; the code is not saved in your browser.',
    steps: ['Requested', 'Ringing', 'Connected', 'Verified', 'Ended'],
    stepHelp: { Requested: 'Your call is queued. Your phone will ring shortly.', Ringing: 'Your phone is ringing. Please answer.', Connected: 'Call connected. Enter the code shown here.', Verified: 'Call verified. Use the menu on your phone.', Ended: 'This call has ended.' },
    verified: 'Call verified.', booked: n => `Appointment #${n} booked. View it on your Appointments page.`,
    how: 'How it works', guide: ['Choose your language and press Call Me.', 'Answer the call. If you hear a trial message first, press any key.', 'Type the six-digit code shown on this page.', 'Pick an option from the menu with your keypad.'],
    keys: 'Phone keypad menu', menu: [['1', 'Medical history'], ['2', 'Book an appointment'], ['3', 'Village doctor visits'], ['4', 'Upcoming appointments'], ['5', 'Staff call back'], ['6 / 7', 'More / previous options'], ['8', 'Repeat'], ['0', 'Main menu'], ['9', 'End call']],
    recent: 'Your recent calls', none: 'No calls yet.', duration: 'Duration', sec: 's',
    outcomes: { SELF_SERVICE_ENDED: 'Completed', APPOINTMENT_BOOKED: 'Appointment booked', CALLBACK_REQUESTED: 'Call back requested', VERIFICATION_FAILED: 'Code not verified', NO_VALID_INPUT: 'No choice made', NO_RESPONSE: 'No response' },
    demoKeypad: 'Demo telephone keypad', demoCode: 'Verification code', verifyDemo: 'Verify demo call',
    errors: { refresh: 'Unable to refresh call status.', request: 'Unable to request a call.', keypad: 'Unable to process keypad input.', cancel: 'Unable to cancel this call.' }
  },
  hi: {
    intro: 'फ़ोन कॉल पाएँ और कीपैड से अपना चिकित्सा इतिहास सुनें, गाँव में अपॉइंटमेंट बुक करें, डॉक्टर के दौरे देखें या स्टाफ़ से वापस कॉल का अनुरोध करें।',
    callIn: 'कॉल की भाषा', notes: 'डॉक्टर के लिखे नोट्स और नाम जैसे दर्ज हैं वैसे ही पढ़े जाते हैं।',
    demo: 'डेमो मोड: कोई फ़ोन कॉल नहीं होगी।', live: 'हम आपके सहेजे गए नंबर पर कॉल करेंगे', ending: 'जिसके अंतिम अंक',
    notReady: 'कॉल का अनुरोध करने के लिए नीचे संचार प्राथमिकताओं में अपना फ़ोन नंबर सहेजें और सहमति दें। क्लिनिक द्वारा कॉलिंग भी चालू होनी चाहिए।',
    wait: 'कृपया प्रतीक्षा करें…', cancel: 'यह कॉल रद्द करें', yourCode: 'आपका एक-बार का कोड', codeHelp: 'कॉल में पूछे जाने पर यह कोड अपने फ़ोन के कीपैड पर दबाएँ।',
    expires: 'समाप्त होगा', keepOpen: 'यह पेज खुला रखें; कोड आपके ब्राउज़र में सहेजा नहीं जाता।',
    steps: ['अनुरोध', 'घंटी', 'जुड़ा', 'सत्यापित', 'समाप्त'],
    stepHelp: { Requested: 'आपकी कॉल कतार में है। जल्द ही फ़ोन बजेगा।', Ringing: 'आपका फ़ोन बज रहा है। कृपया उठाएँ।', Connected: 'कॉल जुड़ गई। यहाँ दिखाया गया कोड दबाएँ।', Verified: 'कॉल सत्यापित। फ़ोन पर मेनू का उपयोग करें।', Ended: 'यह कॉल समाप्त हो गई है।' },
    verified: 'कॉल सत्यापित।', booked: n => `अपॉइंटमेंट #${n} बुक हो गया। इसे अपॉइंटमेंट पेज पर देखें।`,
    how: 'यह कैसे काम करता है', guide: ['अपनी भाषा चुनें और कॉल करें दबाएँ।', 'कॉल उठाएँ। अगर पहले ट्रायल संदेश सुनाई दे, तो कोई भी बटन दबाएँ।', 'इस पेज पर दिखाया गया छह अंकों का कोड दबाएँ।', 'कीपैड से मेनू में से विकल्प चुनें।'],
    keys: 'फ़ोन कीपैड मेनू', menu: [['1', 'चिकित्सा इतिहास'], ['2', 'अपॉइंटमेंट बुक करें'], ['3', 'गाँव में डॉक्टर के दौरे'], ['4', 'आने वाले अपॉइंटमेंट'], ['5', 'स्टाफ़ से वापस कॉल'], ['6 / 7', 'और / पिछले विकल्प'], ['8', 'दोबारा सुनें'], ['0', 'मुख्य मेनू'], ['9', 'कॉल समाप्त']],
    recent: 'आपकी हाल की कॉल', none: 'अभी तक कोई कॉल नहीं।', duration: 'अवधि', sec: 'से.',
    outcomes: { SELF_SERVICE_ENDED: 'पूरी हुई', APPOINTMENT_BOOKED: 'अपॉइंटमेंट बुक हुआ', CALLBACK_REQUESTED: 'वापस कॉल का अनुरोध', VERIFICATION_FAILED: 'कोड सत्यापित नहीं', NO_VALID_INPUT: 'कोई विकल्प नहीं चुना', NO_RESPONSE: 'कोई जवाब नहीं' },
    demoKeypad: 'डेमो फ़ोन कीपैड', demoCode: 'सत्यापन कोड', verifyDemo: 'डेमो कॉल सत्यापित करें',
    errors: { refresh: 'कॉल की स्थिति अपडेट नहीं हो सकी।', request: 'कॉल का अनुरोध नहीं हो सका।', keypad: 'कीपैड इनपुट संसाधित नहीं हो सका।', cancel: 'यह कॉल रद्द नहीं हो सकी।' }
  },
  mr: {
    intro: 'फोन कॉल मिळवा आणि कीपॅडने तुमचा वैद्यकीय इतिहास ऐका, गावात अपॉइंटमेंट बुक करा, डॉक्टरांच्या भेटी पाहा किंवा कर्मचाऱ्यांकडून परत कॉलची विनंती करा.',
    callIn: 'कॉलची भाषा', notes: 'डॉक्टरांनी लिहिलेल्या नोंदी आणि नावे जशी नोंदवली आहेत तशीच वाचली जातात.',
    demo: 'डेमो मोड: कोणताही फोन कॉल होणार नाही.', live: 'आम्ही तुमच्या जतन केलेल्या नंबरवर कॉल करू', ending: 'ज्याचे शेवटचे अंक',
    notReady: 'कॉलची विनंती करण्यासाठी खाली संवाद प्राधान्यांमध्ये तुमचा फोन नंबर जतन करा आणि संमती द्या. क्लिनिकने कॉलिंग सुरू केलेले असणे आवश्यक आहे.',
    wait: 'कृपया थांबा…', cancel: 'हा कॉल रद्द करा', yourCode: 'तुमचा एक-वेळचा कोड', codeHelp: 'कॉलमध्ये विचारल्यावर हा कोड फोनच्या कीपॅडवर दाबा.',
    expires: 'संपेल', keepOpen: 'हे पान उघडे ठेवा; कोड तुमच्या ब्राउझरमध्ये जतन होत नाही.',
    steps: ['विनंती', 'रिंग', 'जोडले', 'पडताळले', 'संपले'],
    stepHelp: { Requested: 'तुमचा कॉल रांगेत आहे. लवकरच फोन वाजेल.', Ringing: 'तुमचा फोन वाजत आहे. कृपया उचला.', Connected: 'कॉल जोडला गेला. येथे दिसणारा कोड दाबा.', Verified: 'कॉल पडताळला. फोनवरील मेनू वापरा.', Ended: 'हा कॉल संपला आहे.' },
    verified: 'कॉल पडताळला.', booked: n => `अपॉइंटमेंट #${n} बुक झाली. ती अपॉइंटमेंट पानावर पाहा.`,
    how: 'हे कसे काम करते', guide: ['तुमची भाषा निवडा आणि कॉल करा दाबा.', 'कॉल उचला. आधी ट्रायल संदेश ऐकू आल्यास कोणतेही बटण दाबा.', 'या पानावर दिसणारा सहा अंकी कोड दाबा.', 'कीपॅडने मेनूमधील पर्याय निवडा.'],
    keys: 'फोन कीपॅड मेनू', menu: [['1', 'वैद्यकीय इतिहास'], ['2', 'अपॉइंटमेंट बुक करा'], ['3', 'गावातील डॉक्टरांच्या भेटी'], ['4', 'आगामी अपॉइंटमेंट'], ['5', 'कर्मचाऱ्यांकडून परत कॉल'], ['6 / 7', 'आणखी / मागील पर्याय'], ['8', 'पुन्हा ऐका'], ['0', 'मुख्य मेनू'], ['9', 'कॉल संपवा']],
    recent: 'तुमचे अलीकडील कॉल', none: 'अजून कोणताही कॉल नाही.', duration: 'कालावधी', sec: 'से.',
    outcomes: { SELF_SERVICE_ENDED: 'पूर्ण', APPOINTMENT_BOOKED: 'अपॉइंटमेंट बुक झाली', CALLBACK_REQUESTED: 'परत कॉलची विनंती', VERIFICATION_FAILED: 'कोड पडताळला नाही', NO_VALID_INPUT: 'पर्याय निवडला नाही', NO_RESPONSE: 'प्रतिसाद नाही' },
    demoKeypad: 'डेमो फोन कीपॅड', demoCode: 'पडताळणी कोड', verifyDemo: 'डेमो कॉल पडताळा',
    errors: { refresh: 'कॉलची स्थिती अद्ययावत होऊ शकली नाही.', request: 'कॉलची विनंती होऊ शकली नाही.', keypad: 'कीपॅड इनपुट प्रक्रिया होऊ शकली नाही.', cancel: 'हा कॉल रद्द होऊ शकला नाही.' }
  }
};
const STEP_KEYS = ['Requested', 'Ringing', 'Connected', 'Verified', 'Ended'];

function stageOf(call) {
  if (!call) return 0;
  if (call.ended) return 4;
  if (call.verified) return 3;
  if (call.answered) return 2;
  if (call.attemptId) return 1;
  return 0;
}

function useCountdown(expiresAt) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => { if (!expiresAt) return undefined; const t = setInterval(() => setNow(Date.now()), 1000); return () => clearInterval(t); }, [expiresAt]);
  if (!expiresAt) return null;
  const left = Math.max(0, Math.floor((new Date(expiresAt).getTime() - now) / 1000));
  return `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
}

function callDuration(a) {
  if (a?.durationSeconds != null) return a.durationSeconds;
  if (a?.startedAt && a?.endedAt) return Math.max(0, Math.round((new Date(a.endedAt) - new Date(a.startedAt)) / 1000));
  return null;
}

export default function SelfServiceCallPanel({ preferences, callingEnabled, mode, simulationAllowed, onChanged, siteLanguage = 'en', jobs = [] }) {
  const t = COPY[siteLanguage] || COPY.en;
  const [request, setRequest] = useState(null);
  const [call, setCall] = useState(null);
  const [digits, setDigits] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [callLanguage, setCallLanguage] = useState(() => (['en', 'hi', 'mr'].includes(siteLanguage) ? siteLanguage : preferences?.language) || 'en');
  const ready = preferences?.consent && preferences?.phone && callingEnabled;
  const active = request && !call?.ended;
  const stage = request ? stageOf(call) : -1;
  const countdown = useCountdown(request?.verificationCode && !call?.ended ? request.expiresAt : null);
  const history = useMemo(() => jobs.filter(j => j.purpose === 'PATIENT_SELF_SERVICE').slice(0, 5), [jobs]);

  useEffect(() => {
    if (!request || call?.ended) return undefined;
    let alive = true;
    const refresh = async () => {
      try {
        const { data } = await api.get(`/voice/self-service/${request.jobId}`);
        if (alive) {
          setCall(data);
          if (data.verified || data.ended) setRequest(previous => previous ? { ...previous, verificationCode: null } : previous);
        }
      } catch (e) { if (alive) setError(e.response?.data?.message || t.errors.refresh); }
    };
    refresh();
    const timer = setInterval(refresh, 3000);
    return () => { alive = false; clearInterval(timer); };
  }, [request?.jobId, call?.ended]);

  async function start() {
    setBusy(true); setError(''); setCall(null); setDigits('');
    try {
      const { data } = await api.post('/voice/self-service', { language: callLanguage });
      setRequest(data);
      await onChanged?.();
    } catch (e) { setError(e.response?.data?.message || t.errors.request); }
    finally { setBusy(false); }
  }

  async function send(value) {
    setBusy(true); setError('');
    try {
      const { data } = await api.post(`/voice/self-service/${request.jobId}/keypad`, { step: call.step, digits: value });
      setCall(data); setDigits('');
      if (data.verified || data.ended) setRequest(previous => ({ ...previous, verificationCode: null }));
      if (data.ended || data.appointmentId) await onChanged?.();
    } catch (e) { setError(e.response?.data?.message || t.errors.keypad); }
    finally { setBusy(false); }
  }

  async function cancel() {
    setBusy(true); setError('');
    try {
      await api.post(`/voice/jobs/${request.jobId}/cancel`);
      setCall(previous => ({ ...previous, ended: true, jobState: 'CANCELLED', prompt: '' }));
      setRequest(previous => ({ ...previous, verificationCode: null }));
      await onChanged?.();
    } catch (e) { setError(e.response?.data?.message || t.errors.cancel); }
    finally { setBusy(false); }
  }

  const date = value => value ? new Intl.DateTimeFormat(siteLanguage, { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Kolkata' }).format(new Date(value)) : '—';

  return <SectionCard title="Call Agent">
    <div className="grid gap-6 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
      <div className="space-y-5">
        <p className="text-slate-700">{t.intro}</p>

        <div className="rounded-2xl border border-brand-100 bg-gradient-to-br from-brand-50 to-white p-5">
          <fieldset disabled={!!active || busy}>
            <legend className="mb-2 text-sm font-semibold text-slate-700">{t.callIn}</legend>
            <div role="radiogroup" aria-label={t.callIn} className="inline-flex rounded-xl border border-brand-200 bg-white p-1">
              {LANGS.map(([code, name]) => <button key={code} type="button" role="radio" aria-checked={callLanguage === code}
                onClick={() => setCallLanguage(code)}
                className={`rounded-lg px-4 py-2 text-sm font-semibold transition ${callLanguage === code ? 'bg-brand-600 text-white' : 'text-brand-800 hover:bg-brand-50'}`}>{name}</button>)}
            </div>
          </fieldset>
          <p className="mt-2 text-xs text-slate-500">{t.notes}</p>
          <p className="mt-4 text-sm text-slate-700">{mode === 'mock' ? t.demo : <>{t.live}{preferences?.phone && <> {t.ending} <span className="font-semibold">{preferences.phone.slice(-4)}</span></>}.</>}</p>
          {!ready && <p className="mt-3 rounded-lg bg-amber-50 p-3 text-sm text-amber-900">{t.notReady}</p>}
          {error && <p role="alert" className="mt-3 rounded-lg bg-red-50 p-3 text-sm text-red-800">{error}</p>}
          <div className="mt-4 flex flex-wrap items-center gap-3">
            <button className={primary} disabled={!ready || busy || !!active} onClick={start}>{busy && !request ? t.wait : 'Call Me'}</button>
            {active && <button className={button} disabled={busy} onClick={cancel}>{t.cancel}</button>}
          </div>
        </div>

        {request && <div className="space-y-4 rounded-2xl border border-slate-200 p-5" aria-live="polite">
          <ol className="flex items-center gap-1" aria-label="Call status">
            {STEP_KEYS.map((key, i) => <li key={key} className="flex flex-1 flex-col items-center gap-1 text-center">
              <span aria-current={i === stage ? 'step' : undefined}
                className={`flex h-8 w-8 items-center justify-center rounded-full border-2 text-sm font-bold ${i < stage ? 'border-brand-600 bg-brand-600 text-white' : i === stage ? 'border-brand-600 bg-white text-brand-700 ring-4 ring-brand-100' : 'border-slate-200 bg-white text-slate-400'}`}>
                {i < stage ? '✓' : i + 1}
              </span>
              <span className={`text-xs ${i <= stage ? 'font-semibold text-slate-800' : 'text-slate-400'}`}>{t.steps[i]}</span>
            </li>)}
          </ol>
          <p role="status" className="rounded-lg bg-slate-50 p-3 text-sm text-slate-700">
            <span className="font-semibold">#{request.jobId}</span> · {t.stepHelp[STEP_KEYS[Math.max(0, stage)]]}
          </p>

          {request.verificationCode && !call?.ended && <div className="rounded-xl border-2 border-dashed border-brand-300 bg-brand-50 p-4 text-center">
            <p className="text-sm font-semibold text-brand-800">{t.yourCode}</p>
            <p aria-label="Call verification code" className="my-3 flex justify-center gap-2 font-display text-4xl font-bold text-slate-900">
              {request.verificationCode.split('').map((d, i) => <span key={i} className="flex h-14 w-11 items-center justify-center rounded-lg bg-white shadow-sm">{d}</span>)}
            </p>
            <p className="text-sm text-slate-700">{t.codeHelp}</p>
            {countdown && <p className="mt-1 text-xs text-slate-500">{t.expires} <span className="font-semibold tabular-nums">{countdown}</span> · {t.keepOpen}</p>}
          </div>}

          {call?.verified && !call.ended && <p className="font-medium text-green-700">{t.verified}</p>}
          {call?.appointmentId && <p className="text-green-700">{t.booked(call.appointmentId)}</p>}

          {simulationAllowed && call?.mode === 'mock' && call.attemptId && !call.ended && <div className="space-y-3 border-t pt-3">
            <p className="font-semibold">{t.demoKeypad}</p>
            <p aria-label="Current call prompt" className="rounded bg-slate-50 p-3">{call.prompt}</p>
            {call.state === 'VERIFY' ? <form onSubmit={e => { e.preventDefault(); send(digits); }} className="flex flex-wrap gap-3">
              <label className="text-sm">{t.demoCode}<input aria-label="Enter verification code" autoComplete="off" inputMode="numeric" maxLength={6} value={digits} onChange={e => setDigits(e.target.value.replace(/\D/g, ''))} className="ml-2 rounded border p-2" /></label>
              <button className={button} disabled={busy || digits.length !== 6}>{t.verifyDemo}</button>
            </form> : <div className="grid max-w-xs grid-cols-3 gap-2">{['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'].map(digit => <button className={button} aria-label={`Press ${digit}`} key={digit} disabled={busy} onClick={() => send(digit)}>{digit}</button>)}</div>}
          </div>}
        </div>}

        <div>
          <h4 className="mb-2 text-sm font-semibold text-slate-800">{t.recent}</h4>
          {!history.length ? <p className="text-sm text-slate-500">{t.none}</p> : <ul className="divide-y divide-slate-100 rounded-xl border border-slate-200">
            {history.map(j => { const a = j.attempts?.[0]; const secs = callDuration(a); return <li key={j.id} className="flex flex-wrap items-center justify-between gap-2 px-4 py-3 text-sm">
              <span className="text-slate-700">{date(a?.startedAt || j.scheduledAt)}</span>
              <span className="text-slate-500">{(LANGS.find(([c]) => c === a?.language) || [])[1] || '—'}{secs != null && <> · {t.duration} {secs}{t.sec}</>}</span>
              <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700">{t.outcomes[a?.outcome] || (a?.outcome || j.state)}</span>
            </li>; })}
          </ul>}
        </div>
      </div>

      <aside className="space-y-5">
        <div className="rounded-2xl border border-slate-200 p-5">
          <h4 className="mb-3 text-sm font-semibold text-slate-800">{t.how}</h4>
          <ol className="space-y-3">{t.guide.map((g, i) => <li key={i} className="flex gap-3 text-sm text-slate-700">
            <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-brand-100 text-xs font-bold text-brand-800">{i + 1}</span>{g}</li>)}</ol>
        </div>
        <div className="rounded-2xl border border-slate-200 p-5">
          <h4 className="mb-3 text-sm font-semibold text-slate-800">{t.keys}</h4>
          <dl className="grid grid-cols-1 gap-2">{t.menu.map(([key, label]) => <div key={key} className="flex items-center gap-3 text-sm">
            <dt className="flex h-8 min-w-[3rem] items-center justify-center rounded-lg border border-slate-300 bg-slate-50 px-2 font-mono font-bold text-slate-800 shadow-sm">{key}</dt>
            <dd className="text-slate-700">{label}</dd></div>)}</dl>
        </div>
      </aside>
    </div>
  </SectionCard>;
}
