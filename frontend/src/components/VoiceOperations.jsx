import React, { useState } from 'react';
import SectionCard from './SectionCard';
import { voiceAction, downloadVoiceMetrics } from '../api/voice';

const copy = {
  en: { title: 'Communication operations', patient: 'Patient ID', evidence: 'Verification or review reference (no medical details)', verify: 'Attest contact verification', review: 'Review number suppression', callback: 'Callback request ID', assignee: 'Assigned staff user ID', assign: 'Assign callback', export: 'Download metrics CSV', note: 'Verify contact ownership through your clinic process before attesting. Suppression review does not grant calling consent.' },
  hi: { title: 'संचार प्रबंधन', patient: 'रोगी आईडी', evidence: 'सत्यापन या समीक्षा संदर्भ (चिकित्सा विवरण न लिखें)', verify: 'संपर्क सत्यापन दर्ज करें', review: 'नंबर प्रतिबंध की समीक्षा करें', callback: 'कॉलबैक अनुरोध आईडी', assignee: 'नियुक्त स्टाफ यूज़र आईडी', assign: 'कॉलबैक सौंपें', export: 'मेट्रिक्स CSV डाउनलोड करें', note: 'सत्यापन दर्ज करने से पहले क्लिनिक प्रक्रिया से नंबर का स्वामित्व जाँचें। प्रतिबंध समीक्षा कॉल की सहमति नहीं देती।' },
  mr: { title: 'संपर्क व्यवस्थापन', patient: 'रुग्ण आयडी', evidence: 'पडताळणी किंवा पुनरावलोकन संदर्भ (वैद्यकीय तपशील नको)', verify: 'संपर्क पडताळणी नोंदवा', review: 'नंबर प्रतिबंधाचे पुनरावलोकन करा', callback: 'कॉलबॅक विनंती आयडी', assignee: 'नियुक्त कर्मचारी यूजर आयडी', assign: 'कॉलबॅक सोपवा', export: 'मेट्रिक्स CSV डाउनलोड करा', note: 'पडताळणी नोंदवण्यापूर्वी क्लिनिक प्रक्रियेद्वारे नंबरची मालकी तपासा. प्रतिबंध पुनरावलोकन कॉलची संमती देत नाही.' }
};
const button = 'rounded border border-brand-200 p-2 text-sm font-semibold disabled:opacity-50';
export default function VoiceOperations({ role, language, perform, busy }) {
  const t = copy[language] || copy.en;
  const [patient, setPatient] = useState(''); const [evidence, setEvidence] = useState('');
  const [callback, setCallback] = useState(''); const [assignee, setAssignee] = useState('');
  const field = (name, value, set) => <label className="text-sm">{name}<input type="number" min="1" className="mt-1 block rounded border p-2" value={value} onChange={e => set(e.target.value)} /></label>;
  return <SectionCard title={t.title}>
    <button className={button} disabled={busy} onClick={() => perform(downloadVoiceMetrics)}>{t.export}</button>
    {role === 'admin' && <div className="mt-4 space-y-3"><p className="text-sm">{t.note}</p>{field(t.patient, patient, setPatient)}
      <label className="block text-sm">{t.evidence}<input className="mt-1 block w-full rounded border p-2" minLength={10} maxLength={200} value={evidence} onChange={e => setEvidence(e.target.value)} /></label>
      <div className="flex flex-wrap gap-2">{[['verify', t.verify], ['review-suppression', t.review]].map(([path, label]) => <button key={path} className={button} disabled={busy || Number(patient) < 1 || evidence.trim().length < 10} onClick={() => { if (window.confirm(label)) perform(() => voiceAction(`patients/${patient}/${path}`, { value: evidence })); }}>{label}</button>)}</div></div>}
    {role !== 'patient' && <div className="mt-4 flex flex-wrap items-end gap-3">{field(t.callback, callback, setCallback)}{field(t.assignee, assignee, setAssignee)}<button className={button} disabled={busy || Number(callback) < 1 || Number(assignee) < 1} onClick={() => perform(() => voiceAction(`callbacks/${callback}/assign`, { userId: Number(assignee) }))}>{t.assign}</button></div>}
  </SectionCard>;
}
