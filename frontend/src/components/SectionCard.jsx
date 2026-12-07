import LocalizedText from './LocalizedText';
import React from 'react';
import clsx from 'clsx';

const tones = {
  default: 'border border-line bg-white',
  sunken: 'bg-paper-sunken',
  highlight: 'border border-brand-100 bg-brand-50/60'
};

/** A titled panel. `description` and `tone` are optional; existing callers render exactly as before. */
export default function SectionCard({ title, action, children, className, description, tone = 'default' }) {
  return (
    <section className={clsx('w-full rounded-lg p-4 sm:p-5', tones[tone] || tones.default, className)}>
      <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <h3 className="text-base font-semibold text-slate-950"><LocalizedText text={title} /></h3>
          {description && <p className="mt-0.5 text-sm text-slate-500"><LocalizedText text={description} /></p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}
