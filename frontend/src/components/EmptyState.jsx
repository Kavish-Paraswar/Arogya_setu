import LocalizedText from './LocalizedText';
import React from 'react';
import { Sprout } from 'lucide-react';
import { RouteMotif, VillageMotif } from './Motifs';

/** Empty state. `motif` ('route' | 'village') swaps the icon for a small line drawing. */
export default function EmptyState({ icon: Icon = Sprout, title, text, action, motif }) {
  return (
    <div className="rounded-lg border border-dashed border-line-strong bg-paper/60 px-6 py-8 text-center">
      {motif === 'route' ? (
        <RouteMotif className="mx-auto h-14 w-48 text-brand-600" />
      ) : motif === 'village' ? (
        <VillageMotif className="mx-auto h-12 w-48 text-brand-600" />
      ) : (
        <span className="mx-auto flex h-11 w-11 items-center justify-center rounded-full bg-white text-brand-700 ring-1 ring-line">
          <Icon size={20} strokeWidth={1.8} aria-hidden="true" />
        </span>
      )}
      <h3 className="mt-4 text-base font-semibold text-slate-950"><LocalizedText text={title} /></h3>
      {text && <p className="mx-auto mt-1.5 max-w-md text-sm leading-6 text-slate-600"><LocalizedText text={text} /></p>}
      {action && <div className="mt-5 flex justify-center">{action}</div>}
    </div>
  );
}
