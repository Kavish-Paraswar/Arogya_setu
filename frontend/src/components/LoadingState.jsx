import React from 'react';
import clsx from 'clsx';

export function LoadingSpinner({ label = 'Loading' }) {
  return (
    <div className="flex items-center gap-2 text-sm font-medium text-slate-600" role="status">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-brand-200 border-t-brand-700" aria-hidden="true" />
      {label}
    </div>
  );
}

/** A shimmering placeholder block. Size it with className (for example "h-4 w-32"). */
export function Skeleton({ className }) {
  return <span className={clsx('skeleton block', className)} aria-hidden="true" />;
}

/** A visually hidden status for screen readers, used next to skeletons. */
export function LoadingLabel({ label = 'Loading' }) {
  return <span role="status" className="sr-only">{label}</span>;
}

export function SkeletonCard({ className }) {
  return (
    <div className={clsx('rounded-lg border border-line bg-white p-4', className)} aria-hidden="true">
      <Skeleton className="h-4 w-32" />
      <Skeleton className="mt-4 h-7 w-44" />
      <div className="mt-4 space-y-2">
        <Skeleton className="h-3 w-full" />
        <Skeleton className="h-3 w-2/3" />
      </div>
    </div>
  );
}

/** Skeleton list of `rows` cards with an accessible loading label. */
export function SkeletonList({ rows = 3, label = 'Loading', className }) {
  return (
    <div className={clsx('space-y-3', className)}>
      <LoadingLabel label={label} />
      {Array.from({ length: rows }, (_, index) => (
        <SkeletonCard key={index} />
      ))}
    </div>
  );
}

export function SkeletonTable({ rows = 6, columns = 5, label = 'Loading' }) {
  return (
    <div className="overflow-hidden rounded-lg border border-line bg-white">
      <LoadingLabel label={label} />
      <div className="border-b border-line bg-paper px-4 py-3">
        <Skeleton className="h-3 w-40" />
      </div>
      {Array.from({ length: rows }, (_, row) => (
        <div key={row} className="flex gap-4 border-b border-line/70 px-4 py-3.5 last:border-0" aria-hidden="true">
          {Array.from({ length: columns }, (_, column) => (
            <Skeleton key={column} className={clsx('h-3', column === 0 ? 'w-32' : 'w-20')} />
          ))}
        </div>
      ))}
    </div>
  );
}
