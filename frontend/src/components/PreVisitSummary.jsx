import React, { useState } from 'react';
import { History } from 'lucide-react';
import LocalizedText from './LocalizedText';
import Button from './Button';
import { fetchPreVisitSummary } from '../api/ai';
import { useFeatures } from '../state/useFeatures';
import { apiError } from '../utils/apiError';

/**
 * Doctor-only, opt-in (FEATURE_PREVISIT_SUMMARY_ENABLED). Loads only when the doctor asks, and is read-only:
 * it never fills or changes the visit form.
 */
export default function PreVisitSummary({ appointmentId }) {
  const features = useFeatures();
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  if (!features.previsitSummary || !appointmentId) return null;

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setSummary(await fetchPreVisitSummary(appointmentId));
    } catch (err) {
      setError(apiError(err, 'AI visit summary is temporarily unavailable. Please try again later.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <section className="rounded-md border border-slate-200 bg-slate-50 p-4" aria-label="Before this visit">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="flex items-center gap-2 text-sm font-semibold text-slate-900">
          <History size={16} aria-hidden="true" /> <LocalizedText text="Before this visit" />
        </p>
        {!summary && (
          <Button variant="secondary" size="sm" onClick={load} disabled={loading}>
            <LocalizedText text={loading ? 'Loading summary...' : 'Show history summary'} />
          </Button>
        )}
      </div>
      {error && <p role="alert" className="mt-2 text-sm text-rose-700">{error}</p>}
      {summary && summary.bullets?.length === 0 && (
        <p className="mt-2 text-sm text-slate-600"><LocalizedText text="No earlier records with you for this patient." /></p>
      )}
      {summary && summary.bullets?.length > 0 && (
        <>
          <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
            {summary.bullets.map((bullet, index) => <li key={index}>{bullet}</li>)}
          </ul>
          <p className="mt-2 text-xs text-slate-500">
            <LocalizedText text={summary.generatedBy === 'ai'
              ? 'AI summary of your earlier records. Check the records before relying on it.'
              : 'Most recent entries (AI summary unavailable).'} />
          </p>
        </>
      )}
    </section>
  );
}
