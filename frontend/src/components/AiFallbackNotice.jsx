import React from 'react';
import { CloudOff } from 'lucide-react';
import LocalizedText from './LocalizedText';

// Shown when the API answered with a safe default because the AI assistant was unavailable (source === 'fallback').
// A missing source means a model answer, so older API versions show nothing.
export const FALLBACK_MESSAGE = 'AI assistant is unavailable right now; showing general guidance.';

export default function AiFallbackNotice({ source, message = FALLBACK_MESSAGE }) {
  if (source !== 'fallback') return null;
  return (
    <p role="status" className="flex items-start gap-2 rounded-md border border-slate-300 bg-slate-100 p-3 text-sm text-slate-700">
      <CloudOff size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
      <span><LocalizedText text={message} /></span>
    </p>
  );
}
