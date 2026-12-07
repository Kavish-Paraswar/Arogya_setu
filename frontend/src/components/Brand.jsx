import LocalizedText from './LocalizedText';
import React from 'react';
import { BrandMark } from './Motifs';

/** Logo lockup. The tagline hides on narrow screens so the header never wraps. */
export default function Brand({ compact = false }) {
  return (
    <div className="flex min-w-0 items-center gap-2.5">
      <BrandMark className="h-9 w-9 shrink-0 sm:h-10 sm:w-10" />
      {!compact && (
        <div className="min-w-0">
          <p className="whitespace-nowrap font-display text-lg font-semibold leading-none text-slate-950">Arogya Rural</p>
          <p className="mt-1 hidden whitespace-nowrap text-xs leading-none text-slate-500 sm:block">
            <LocalizedText text="Healthcare closer to every village" />
          </p>
        </div>
      )}
    </div>
  );
}
