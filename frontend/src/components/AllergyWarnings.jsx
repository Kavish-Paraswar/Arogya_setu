import React from 'react';
import { AlertTriangle } from 'lucide-react';
import LocalizedText from './LocalizedText';
import { checkAllergies } from '../utils/allergyCheck';

/** Opt-in (FEATURE_ALLERGY_CHECK_ENABLED). Shows recorded allergies and warnings; never blocks saving. */
export default function AllergyWarnings({ allergies, medicines }) {
  const warnings = checkAllergies(allergies, medicines);
  return (
    <div className="md:col-span-2" aria-live="polite">
      <p className="text-sm text-slate-600">
        <LocalizedText text="Recorded allergies:" /> {allergies?.trim() ? allergies : <LocalizedText text="None recorded" />}
      </p>
      {warnings.length > 0 && (
        <div role="alert" className="mt-2 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900">
          <p className="flex items-center gap-2 font-semibold">
            <AlertTriangle size={16} aria-hidden="true" /> <LocalizedText text="Check allergies before prescribing" />
          </p>
          <ul className="mt-1 list-disc pl-5">
            {warnings.map((w) => (
              <li key={`${w.kind}-${w.medicine}`}>
                {w.kind === 'related'
                  ? `${w.medicine}: possible cross-reaction with ${w.group} allergy`
                  : `${w.medicine}: patient reports ${w.group} allergy`}
              </li>
            ))}
          </ul>
          <p className="mt-1 text-xs"><LocalizedText text="A reminder only. You can still save the visit." /></p>
        </div>
      )}
    </div>
  );
}
