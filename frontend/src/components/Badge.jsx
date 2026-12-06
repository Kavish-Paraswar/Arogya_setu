import LocalizedText from './LocalizedText';
import React from 'react';
import clsx from 'clsx';

// Every variant key is kept; colours now come from the semantic tokens.
const colors = {
  verified: 'bg-success-50 text-success-700 ring-success-600/20',
  active: 'bg-success-50 text-success-700 ring-success-600/20',
  rejected: 'bg-danger-50 text-danger-700 ring-danger-600/20',
  suspended: 'bg-danger-50 text-danger-700 ring-danger-600/30',
  paid: 'bg-success-50 text-success-700 ring-success-600/20',
  unpaid: 'bg-warning-50 text-warning-700 ring-warning-600/25',
  waived: 'bg-paper-sunken text-slate-700 ring-slate-300/60',
  booked: 'bg-brand-50 text-brand-800 ring-brand-600/20',
  completed: 'bg-info-50 text-info-700 ring-info-600/20',
  cancelled: 'bg-danger-50 text-danger-700 ring-danger-600/20',
  pending: 'bg-warning-50 text-warning-700 ring-warning-600/25',
  warm: 'bg-earth-50 text-earth-700 ring-earth-600/20',
  subtle: 'bg-paper-sunken text-slate-700 ring-slate-300/60'
};

const dots = {
  verified: 'bg-success-600', active: 'bg-success-600', paid: 'bg-success-600',
  rejected: 'bg-danger-600', suspended: 'bg-danger-600', cancelled: 'bg-danger-600',
  unpaid: 'bg-warning-600', pending: 'bg-warning-600',
  booked: 'bg-brand-600', completed: 'bg-info-600', warm: 'bg-earth-500',
  waived: 'bg-slate-400', subtle: 'bg-slate-400'
};

export default function Badge({ label, variant = 'booked', dot = true }) {
  const key = colors[variant] ? variant : 'subtle';
  return (
    <span className={clsx('inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold capitalize ring-1 ring-inset', colors[key])}>
      {dot && <span className={clsx('h-1.5 w-1.5 rounded-full', dots[key])} aria-hidden="true" />}
      <LocalizedText text={label} />
    </span>
  );
}
