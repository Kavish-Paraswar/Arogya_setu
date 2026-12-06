import React from 'react';

// Hand-drawn, monochrome line motifs. They inherit `currentColor`, so colour them with text-* classes.

export function RouteMotif({ className = 'h-24 w-full text-brand-700', label }) {
  return (
    <svg viewBox="0 0 320 96" className={className} role={label ? 'img' : undefined} aria-label={label} aria-hidden={label ? undefined : true} fill="none">
      <path d="M12 76 C 70 76, 70 30, 128 34 S 196 74, 250 46" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeDasharray="2 9" opacity="0.55" />
      <circle cx="12" cy="76" r="5" fill="currentColor" opacity="0.35" />
      <path d="M268 14c-12 0-21 9-21 21 0 16 21 37 21 37s21-21 21-37c0-12-9-21-21-21Z" fill="currentColor" />
      <circle cx="268" cy="35" r="7.5" fill="white" />
    </svg>
  );
}

export function VillageMotif({ className = 'h-16 w-full text-brand-700' }) {
  return (
    <svg viewBox="0 0 320 64" className={className} aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round">
      <path d="M0 60h320" opacity="0.4" />
      <path d="M24 60V34l22-16 22 16v26M38 60V46h16v14" />
      <path d="M92 60V40l16-12 16 12v20" opacity="0.7" />
      <path d="M150 60V30l28-20 28 20v30M168 60V44h20v16" />
      <path d="M236 60V42l14-10 14 10v18" opacity="0.7" />
      <path d="M284 60V48M284 48c-10 0-14-8-12-16 4 4 8 4 12 0 4 4 8 4 12 0 2 8-2 16-12 16Z" opacity="0.8" />
    </svg>
  );
}

export function CalendarMotif({ className = 'h-12 w-12 text-brand-700', day }) {
  return (
    <svg viewBox="0 0 48 48" className={className} aria-hidden="true" fill="none">
      <rect x="5" y="9" width="38" height="34" rx="5" stroke="currentColor" strokeWidth="2" />
      <path d="M5 18h38" stroke="currentColor" strokeWidth="2" />
      <path d="M15 5v8M33 5v8" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
      <path d="M9 43l4-3 4 3 4-3 4 3 4-3 4 3 4-3 3 3" stroke="currentColor" strokeWidth="1.5" opacity="0.5" />
      {day && (
        <text x="24" y="35" textAnchor="middle" fontSize="13" fontWeight="700" fill="currentColor" fontFamily="Mukta, sans-serif">
          {day}
        </text>
      )}
    </svg>
  );
}

/** The Arogya Rural mark: a map pin whose inner circle carries a pulse line. */
export function BrandMark({ className = 'h-10 w-10' }) {
  return (
    <svg viewBox="0 0 40 40" className={className} aria-hidden="true">
      <rect width="40" height="40" rx="10" fill="#125a4d" />
      <path d="M20 8.5c-5.8 0-10.3 4.5-10.3 10.2 0 7.6 10.3 14 10.3 14s10.3-6.4 10.3-14c0-5.7-4.5-10.2-10.3-10.2Z" fill="#fbf8f1" />
      <path d="M13.8 19h3.4l1.6-3.4 2.6 6.6 1.7-3.2h3.1" fill="none" stroke="#125a4d" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
