import React from 'react';
import SectionCard from './SectionCard';
const words = {
  en: ['Attempts', 'Reported duration (seconds)', 'Mean response latency (ms)', 'Measured responses', 'Not measured', 'Telephony estimate', 'Estimate excludes billing rounding, AI and other fees; it is not an invoice.'],
  hi: ['प्रयास', 'दर्ज अवधि (सेकंड)', 'औसत उत्तर समय (मिलीसेकंड)', 'मापे गए उत्तर', 'मापा नहीं गया', 'टेलीफोनी अनुमान', 'अनुमान में बिलिंग राउंडिंग, AI और अन्य शुल्क शामिल नहीं हैं; यह बिल नहीं है।'],
  mr: ['प्रयत्न', 'नोंदवलेला कालावधी (सेकंद)', 'सरासरी उत्तर वेळ (मिलिसेकंद)', 'मोजलेली उत्तरे', 'मोजलेले नाही', 'टेलिफोनी अंदाज', 'अंदाजात बिलिंग राउंडिंग, AI आणि इतर शुल्क समाविष्ट नाहीत; हे बिल नाही.']
};
export default function VoiceMetrics({ metrics, language, t }) {
  const w = words[language] || words.en;
  return <SectionCard title={t.outcome}><div className="grid gap-3 sm:grid-cols-2">{Object.entries(metrics || {}).map(([mode, m]) => <div key={mode} className="rounded border p-3">
    <p className="font-semibold">{mode === 'mock' ? t.mock : t.live}</p>
    <dl className="mt-2 space-y-1 text-sm">{[[t.jobs,m.jobs],[w[0],m.attempts],[w[1],m.reportedDurationSeconds ?? 0],[w[2],m.meanResponseLatencyMs == null ? w[4] : Number(m.meanResponseLatencyMs).toFixed(1)],[w[3],m.measuredResponses ?? 0],[w[5],m.estimatedTelephonyCost == null ? w[4] : `${m.estimatedTelephonyCost} ${m.estimateCurrency}`]].map(([key,value]) => <div key={key} className="flex justify-between gap-3"><dt>{key}</dt><dd>{value}</dd></div>)}</dl>
    <p className="mt-2 text-xs text-slate-500">{w[6]}</p>
  </div>)}</div></SectionCard>;
}
