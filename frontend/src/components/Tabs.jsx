import React, { useRef } from 'react';
import clsx from 'clsx';
import LocalizedText from './LocalizedText';

/**
 * Accessible tabs (roving tabindex, arrow/Home/End keys). Controlled: pass `value` and `onChange`.
 * `tabs` is a list of { value, label }. Render the panel yourself with id `${idBase}-panel-${value}`.
 */
export default function Tabs({ tabs, value, onChange, idBase = 'tabs', label, className }) {
  const refs = useRef([]);
  const index = Math.max(0, tabs.findIndex((tab) => tab.value === value));
  const focus = (next) => {
    const target = (next + tabs.length) % tabs.length;
    refs.current[target]?.focus();
    onChange(tabs[target].value);
  };
  const onKeyDown = (event) => {
    if (event.key === 'ArrowRight') { event.preventDefault(); focus(index + 1); }
    if (event.key === 'ArrowLeft') { event.preventDefault(); focus(index - 1); }
    if (event.key === 'Home') { event.preventDefault(); focus(0); }
    if (event.key === 'End') { event.preventDefault(); focus(tabs.length - 1); }
  };
  return (
    <div role="tablist" aria-label={label} className={clsx('inline-flex gap-1 rounded-lg bg-paper-sunken p-1', className)} onKeyDown={onKeyDown}>
      {tabs.map((tab, i) => {
        const selected = tab.value === value;
        return (
          <button
            key={tab.value}
            ref={(node) => { refs.current[i] = node; }}
            type="button"
            role="tab"
            id={`${idBase}-tab-${tab.value}`}
            aria-selected={selected}
            aria-controls={`${idBase}-panel-${tab.value}`}
            tabIndex={selected ? 0 : -1}
            onClick={() => onChange(tab.value)}
            className={clsx(
              'h-9 rounded-md px-3 text-sm font-semibold',
              selected ? 'bg-white text-slate-950 shadow-card ring-1 ring-line' : 'text-slate-600 hover:text-slate-900'
            )}
          >
            {typeof tab.label === 'string' ? <LocalizedText text={tab.label} /> : tab.label}
          </button>
        );
      })}
    </div>
  );
}
