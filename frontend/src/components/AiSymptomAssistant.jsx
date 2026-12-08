import LocalizedText from './LocalizedText';
import AiFallbackNotice from './AiFallbackNotice';
import { apiError } from '../utils/apiError';
import React, { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Bot, IndianRupee, Languages, Mic, Phone, Send, ShieldAlert, Sparkles, Square, Stethoscope, Volume2 } from 'lucide-react';
import { analyzeSymptoms, transcribeVoice } from '../api/ai';
import { useLocale } from '../state/LocaleContext';
import { useFeatures } from '../state/useFeatures';
import { formatCurrency, getDoctorName, getSpecializationName, normalizeDoctor } from '../utils/formatters';
import Button from './Button';
import EmptyState from './EmptyState';
import ProfileAvatar from './ProfileAvatar';
import SectionCard from './SectionCard';
import { useAiWarmup } from '../api/aiWarmup';

const urgencyStyles = {
  LOW: 'border-field-100 bg-field-50 text-field-700',
  MEDIUM: 'border-turmeric-100 bg-turmeric-50 text-turmeric-800',
  HIGH: 'border-earth-200 bg-earth-50 text-earth-700',
  EMERGENCY: 'border-danger-600/30 bg-danger-50 text-danger-700'
};

// Level meter: how many of the four segments light up, and in which colour.
const urgencyLevels = { LOW: 1, MEDIUM: 2, HIGH: 3, EMERGENCY: 4 };
const urgencyBar = { LOW: 'bg-field-500', MEDIUM: 'bg-turmeric-400', HIGH: 'bg-earth-500', EMERGENCY: 'bg-danger-600' };

const urgencyLabels = {
  LOW: 'Low urgency',
  MEDIUM: 'Medium urgency',
  HIGH: 'High urgency',
  EMERGENCY: 'Emergency'
};

const voiceLanguages = [
  { code: 'en', label: 'English', speech: 'en-US' },
  { code: 'hi', label: 'हिंदी', speech: 'hi-IN' },
  { code: 'mr', label: 'मराठी', speech: 'mr-IN' }
];

export default function AiSymptomAssistant({ compact = false, doctorLimit, title = 'AI Symptom Assistant' }) {
  useAiWarmup();
  const locale = useLocale();
  const features = useFeatures();
  const t = (text) => (locale?.translate ? locale.translate(text) : text);
  const [symptoms, setSymptoms] = useState('');
  const [language, setLanguage] = useState(() => {
    const current = locale?.language || 'en';
    return voiceLanguages.some((item) => item.code === current) ? current : 'en';
  });
  const [assessment, setAssessment] = useState(null);
  const [doctors, setDoctors] = useState([]);
  const [loading, setLoading] = useState(false);
  const [recording, setRecording] = useState(false);
  const [transcribing, setTranscribing] = useState(false);
  const [error, setError] = useState('');
  const mediaRecorderRef = useRef(null);
  const streamRef = useRef(null);
  const chunksRef = useRef([]);

  const visibleDoctors = doctorLimit ? doctors.slice(0, doctorLimit) : doctors;

  useEffect(() => {
    const current = locale?.language || 'en';
    if (voiceLanguages.some((item) => item.code === current)) {
      setLanguage(current);
    }
  }, [locale?.language]);

  const updateLanguage = (code) => {
    setLanguage(code);
    locale?.setLanguage?.(code);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const cleaned = symptoms.trim();
    setError('');

    if (cleaned.length < 5) {
      setError('Describe your symptoms in at least 5 characters.');
      return;
    }

    setLoading(true);
    try {
      const data = await analyzeSymptoms({ symptoms: cleaned, language });
      setAssessment(data.assessment || null);
      setDoctors((data.doctors || []).map(normalizeDoctor));
    } catch (err) {
      setAssessment(null);
      setDoctors([]);
      setError(apiError(err, 'AI symptom assistant is temporarily unavailable.'));
    } finally {
      setLoading(false);
    }
  };

  const startRecording = async () => {
    setError('');
    if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder) {
      setError('Voice recording is not supported in this browser. Please type symptoms manually.');
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      chunksRef.current = [];
      const options = window.MediaRecorder.isTypeSupported?.('audio/webm') ? { mimeType: 'audio/webm' } : undefined;
      const recorder = new MediaRecorder(stream, options);
      mediaRecorderRef.current = recorder;
      recorder.ondataavailable = (event) => {
        if (event.data?.size > 0) {
          chunksRef.current.push(event.data);
        }
      };
      recorder.onstop = () => {
        setRecording(false);
        stream.getTracks().forEach((track) => track.stop());
        const audioBlob = new Blob(chunksRef.current, { type: recorder.mimeType || 'audio/webm' });
        handleTranscription(audioBlob);
      };
      recorder.start();
      setRecording(true);
    } catch (err) {
      setError('Microphone access failed. Please allow microphone access or type symptoms manually.');
    }
  };

  const stopRecording = () => {
    const recorder = mediaRecorderRef.current;
    if (recorder && recorder.state !== 'inactive') {
      recorder.stop();
    }
  };

  const handleTranscription = async (audioBlob) => {
    if (!audioBlob || audioBlob.size === 0) {
      setError('No voice recording was captured.');
      return;
    }
    setTranscribing(true);
    try {
      const response = await transcribeVoice(audioBlob, language);
      setSymptoms(response.text || '');
      if (response.language && voiceLanguages.some((item) => item.code === response.language)) {
        updateLanguage(response.language);
      }
    } catch (err) {
      setError(apiError(err, 'Voice transcription is temporarily unavailable. Please type symptoms manually.'));
    } finally {
      setTranscribing(false);
    }
  };

  const readResponse = () => {
    if (!assessment) return;
    if (!window.speechSynthesis) {
      setError('Read aloud is not supported in this browser.');
      return;
    }
    const speechLanguage = voiceLanguages.find((item) => item.code === language)?.speech || 'en-US';
    const text = [
      `${t('Recommended specialization:')} ${assessment.recommendedSpecialization}`,
      assessment.reason,
      assessment.recommendation,
      ...(assessment.warningSigns?.length ? [`${t('Warning signs')}: ${assessment.warningSigns.join(', ')}`] : [])
    ].filter(Boolean).join('. ');
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = speechLanguage;
    window.speechSynthesis.speak(utterance);
  };

  return (
    <SectionCard
      title={title}
    >
      <div className={compact ? 'grid gap-4 xl:grid-cols-[0.9fr_1.1fr]' : 'space-y-5'}>
        <form className="space-y-4" onSubmit={handleSubmit}>
          <div className="rounded-md border border-warning-600/25 bg-warning-50 p-3 text-sm leading-6 text-warning-700">
            <p className="flex items-start gap-2">
              <ShieldAlert size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
              <span><LocalizedText text="This assistant provides preliminary triage guidance only and does not provide a medical diagnosis." /></span>
            </p>
            {features.triageTrends && (
              <p className="mt-2 text-xs text-warning-700">
                <LocalizedText text="The clinic keeps an anonymous count of results (date, village, specialty and urgency, never your name or symptoms) to spot local health trends." />
              </p>
            )}
          </div>

          <label className="block text-sm font-medium text-slate-700">
            <span className="flex items-center gap-2">
              <Languages size={16} className="text-brand-700" aria-hidden="true" /> <LocalizedText text="Language" /> </span>
            <span className="mt-2 grid grid-cols-3 gap-1 rounded-lg bg-paper-sunken p-1">
              {voiceLanguages.map((item) => (
                <button
                  key={item.code}
                  type="button"
                  onClick={() => updateLanguage(item.code)}
                  aria-pressed={language === item.code}
                  className={`h-10 rounded-md text-sm font-semibold ${
                    language === item.code ? 'bg-white text-brand-800 shadow-card ring-1 ring-line' : 'text-slate-600 hover:text-slate-900'
                  }`}
                  disabled={loading || recording || transcribing}
                >
                  {item.label}
                </button>
              ))}
            </span>
          </label>

          <div className="rounded-lg border border-dashed border-line-strong p-3">
            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <p className="flex items-center gap-2 text-sm font-semibold text-slate-950">
                <LocalizedText text="Voice symptoms" />
                <span className="rounded-full bg-paper-sunken px-2 py-0.5 text-[0.7rem] font-medium text-slate-500"><LocalizedText text="optional" /></span>
                {recording && <span className="h-2 w-2 animate-pulse rounded-full bg-danger-600" aria-hidden="true" />}
              </p>
              <div className="flex flex-wrap gap-2">
                {recording ? (
                  <Button type="button" variant="danger" size="sm" icon={Square} onClick={stopRecording}> <LocalizedText text="Stop Recording" /> </Button>
                ) : (
                  <Button type="button" variant="secondary" size="sm" icon={Mic} onClick={startRecording} disabled={loading || transcribing}> <LocalizedText text="Start Recording" /> </Button>
                )}
              </div>
            </div>
            <p className="mt-2 text-sm text-slate-600">
              <LocalizedText text={recording ? 'Recording...' : transcribing ? 'Transcribing voice...' : 'Record in English, Hindi, or Marathi, then edit the text before analysis.'} />
            </p>
          </div>

          <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Symptoms" /> <textarea
              value={symptoms}
              onChange={(event) => setSymptoms(event.target.value)}
              rows={compact ? 4 : 5}
              className="field-control mt-1.5 py-2.5 leading-6"
              placeholder={t('Example: skin rash and severe itching for two days')}
              disabled={loading || transcribing}
            />
          </label>

          {error && <p className="rounded-md border border-danger-600/20 bg-danger-50 px-3 py-2 text-sm font-medium text-danger-700"><LocalizedText text={error} /></p>}

          <Button type="submit" icon={loading ? Sparkles : Send} loading={loading} disabled={loading} className={compact ? 'w-full sm:w-auto' : ''}>
            <LocalizedText text={loading ? 'Analyzing...' : 'Analyze Symptoms'} />
          </Button>
        </form>

        <div className="space-y-4">
          {assessment ? (
            <>
              <AiFallbackNotice source={assessment.source} />
              <div className={`rounded-lg border p-4 ${urgencyStyles[assessment.urgency] || urgencyStyles.MEDIUM}`}>
                <p className="text-xs font-semibold uppercase tracking-[0.12em] opacity-80"><LocalizedText text="How urgent it sounds" /></p>
                <div className="mt-2 flex items-center gap-3">
                  <span className="flex flex-1 gap-1" aria-hidden="true">
                    {[1, 2, 3, 4].map((step) => (
                      <span key={step} className={`h-2 flex-1 rounded-full ${step <= (urgencyLevels[assessment.urgency] || 2) ? urgencyBar[assessment.urgency] || urgencyBar.MEDIUM : 'bg-white/80 ring-1 ring-inset ring-line'}`} />
                    ))}
                  </span>
                  <span className="shrink-0 text-sm font-bold">{t(urgencyLabels[assessment.urgency] || assessment.urgency)}</span>
                </div>
              </div>
              {assessment.urgency === 'EMERGENCY' && (
                <div role="alert" className="rounded-lg border-2 border-danger-600 bg-danger-50 p-4 text-danger-700">
                  <p className="flex items-center gap-2 text-base font-bold">
                    <AlertTriangle size={20} aria-hidden="true" /> <LocalizedText text="This may be an emergency" />
                  </p>
                  <p className="mt-1 text-sm leading-6">
                    <LocalizedText text="Call 108 for an ambulance now, or go to the nearest hospital. Do not wait for an appointment." />
                  </p>
                  <a href="tel:108" className="mt-3 inline-flex h-12 items-center gap-2 rounded-md bg-danger-700 px-5 text-base font-semibold text-white hover:bg-danger-600">
                    <Phone size={16} aria-hidden="true" /> <LocalizedText text="Call 108" />
                  </a>
                </div>
              )}
              <div className="rounded-lg border border-line bg-white p-4">
                <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                  <p className="flex items-center gap-2 text-sm font-semibold text-brand-700">
                    <Bot size={18} aria-hidden="true" /> <LocalizedText text="AI assessment" /> </p>
                  <Button type="button" variant="secondary" size="sm" icon={Volume2} onClick={readResponse}> <LocalizedText text="Read Response" /> </Button>
                </div>
                <div className="mt-3 grid gap-3 text-sm text-slate-700">
                  <p>
                    <span className="font-semibold text-slate-950"><LocalizedText text="Recommended specialization:" /> </span>
                    {assessment.recommendedSpecialization}
                  </p>
                  <p>
                    <span className="font-semibold text-slate-950"><LocalizedText text="Reason:" /> </span>
                    {assessment.reason}
                  </p>
                  <p>
                    <span className="font-semibold text-slate-950"><LocalizedText text="Next step:" /> </span>
                    {assessment.recommendation}
                  </p>
                </div>
              </div>

              <div className="rounded-lg border border-line bg-white p-4">
                <p className="flex items-center gap-2 text-sm font-semibold text-slate-950">
                  <AlertTriangle size={17} className="text-warning-600" aria-hidden="true" /> <LocalizedText text="Warning signs" /> </p>
                {assessment.warningSigns?.length > 0 ? (
                  <ul className="mt-3 grid gap-2 text-sm text-slate-700">
                    {assessment.warningSigns.map((item) => (
                      <li key={item} className="rounded-md bg-warning-50 px-3 py-2 text-warning-700">
                        {item}
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-2 text-sm text-slate-600"><LocalizedText text="No specific warning signs were returned." /></p>
                )}
              </div>

              <div className="space-y-3">
                <div className="flex items-center justify-between gap-3">
                  <p className="text-sm font-semibold text-slate-950"><LocalizedText text="Matching doctors" /></p>
                  {doctorLimit && doctors.length > doctorLimit && (
                    <Button as={Link} to="/doctors" variant="secondary" size="sm"> <LocalizedText text="View all" /> </Button>
                  )}
                </div>
                {visibleDoctors.length > 0 ? (
                  <div className="grid gap-3">
                    {visibleDoctors.map((doctor) => (
                      <div key={doctor.id} className="flex flex-wrap items-center gap-3 rounded-lg border border-line bg-white p-3">
                        <ProfileAvatar name={getDoctorName(doctor)} role="doctor" size="sm" shape="circle" />
                        <div className="min-w-0 flex-1">
                          <p className="truncate text-sm font-semibold text-slate-950">{getDoctorName(doctor)}</p>
                          <p className="flex flex-wrap items-center gap-x-2 text-xs text-slate-600">
                            <span className="inline-flex items-center gap-1"><Stethoscope size={13} className="text-brand-700" aria-hidden="true" />{getSpecializationName(doctor)}</span>
                            <span className="inline-flex items-center gap-0.5"><IndianRupee size={12} className="text-slate-500" aria-hidden="true" />{formatCurrency(doctor.consultationFee || 0)}</span>
                          </p>
                        </div>
                        <div className="flex w-full gap-2 sm:w-auto">
                          <Button as={Link} to={`/doctors/${doctor.id}`} variant="secondary" size="sm" className="flex-1"> <LocalizedText text="View Schedule" /> </Button>
                          <Button as={Link} to="/appointments" size="sm" className="flex-1"> <LocalizedText text="Book Appointment" /> </Button>
                        </div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <EmptyState
                    icon={Stethoscope}
                    title="No matching doctors found"
                    text="The specialization exists, but no doctors are registered for it yet."
                  />
                )}
              </div>
            </>
          ) : (
            <div className="rounded-lg border border-dashed border-line-strong bg-paper-sunken/60 p-5">
              <p className="flex items-center gap-2 text-sm font-semibold text-slate-950">
                <Sparkles size={17} className="text-brand-700" aria-hidden="true" />
                <LocalizedText text="Awaiting symptoms" />
              </p>
              <p className="mt-2 text-sm leading-6 text-slate-600">
                <LocalizedText text="The recommendation will use only the doctor specializations currently stored in Arogya Rural." />
              </p>
            </div>
          )}
        </div>
      </div>
    </SectionCard>
  );
}
