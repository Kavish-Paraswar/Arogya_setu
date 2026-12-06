import React, { useState } from 'react';
import { Sparkles, Volume2 } from 'lucide-react';
import LocalizedText from './LocalizedText';
import Button from './Button';
import { explainInMyLanguage } from '../api/ai';
import { useFeatures } from '../state/useFeatures';
import { useLocale } from '../state/LocaleContext';
import { apiError } from '../utils/apiError';

const speechLanguage = { en: 'en-IN', hi: 'hi-IN', mr: 'mr-IN' };

export const canExplain = (features, role) => Boolean(features?.explain) && role === 'patient';

/** Patient-only, opt-in (FEATURE_EXPLAIN_ENABLED). Read-only: it never changes the record. */
export default function AiExplain({ kind, id, role }) {
  const features = useFeatures();
  const { language } = useLocale();
  const [explanation, setExplanation] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  if (!canExplain(features, role)) return null;

  const explain = async () => {
    setLoading(true);
    setError('');
    try {
      const response = await explainInMyLanguage({ kind, id, language });
      setExplanation(response.explanation || '');
    } catch (err) {
      setError(apiError(err, 'AI explanation is temporarily unavailable. Please try again later.'));
    } finally {
      setLoading(false);
    }
  };

  const readAloud = () => {
    if (!window.speechSynthesis || !explanation) return;
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(explanation);
    utterance.lang = speechLanguage[language] || 'en-IN';
    window.speechSynthesis.speak(utterance);
  };

  return (
    <div className="mt-3">
      <Button variant="subtle" size="sm" icon={Sparkles} onClick={explain} disabled={loading}>
        <LocalizedText text={loading ? 'Explaining...' : 'Explain in my language'} />
      </Button>
      {error && <p role="alert" className="mt-2 text-sm text-rose-700">{error}</p>}
      {explanation && (
        <div className="mt-2 rounded-md border border-brand-100 bg-brand-50 p-3 text-sm leading-6 text-slate-700">
          <p lang={language}>{explanation}</p>
          <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs text-slate-500">
              <LocalizedText text="AI explanation for understanding only. Follow your doctor's instructions." />
            </p>
            {typeof window !== 'undefined' && window.speechSynthesis && (
              <Button variant="secondary" size="sm" icon={Volume2} onClick={readAloud}>
                <LocalizedText text="Read aloud" />
              </Button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
