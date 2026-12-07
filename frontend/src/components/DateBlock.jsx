import React from 'react';
import clsx from 'clsx';
import { useLocale } from '../state/LocaleContext';

const localeTag = { en: 'en-IN', hi: 'hi-IN', mr: 'mr-IN' };

/** Parses a YYYY-MM-DD string as a local date (never shifted by time zones). */
export const parseLocalDate = (value) => {
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value ?? ''));
  if (!match) return null;
  const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return Number.isNaN(date.getTime()) ? null : date;
};

const startOfToday = () => { const now = new Date(); return new Date(now.getFullYear(), now.getMonth(), now.getDate()); };
const isoDay = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** Whole days from today to the date (0 today, 1 tomorrow, -1 yesterday). */
export const daysFromToday = (value) => {
  const date = parseLocalDate(value);
  // Rounded, so a daylight-saving shift between the two midnights cannot skew the count.
  return date ? Math.round((date - startOfToday()) / 86400000) : null;
};

const phrases = {
  en: { 0: 'Today', 1: 'Tomorrow', '-1': 'Yesterday', future: (n) => `in ${n} days`, past: (n) => `${n} days ago` },
  hi: { 0: 'आज', 1: 'कल', '-1': 'कल (बीता)', future: (n) => `${n} दिन में`, past: (n) => `${n} दिन पहले` },
  mr: { 0: 'आज', 1: 'उद्या', '-1': 'काल', future: (n) => `${n} दिवसांनी`, past: (n) => `${n} दिवसांपूर्वी` }
};

/** "Today", "Tomorrow", "in 3 days", in the current UI language. */
export function RelativeDay({ date, className }) {
  const { language } = useLocale();
  const diff = daysFromToday(date);
  if (diff === null) return null;
  const p = phrases[language] || phrases.en;
  const text = p[String(diff)] || (diff > 0 ? p.future(diff) : p.past(Math.abs(diff)));
  return <span className={className}>{text}</span>;
}

/** Tear-off style date block: weekday, day number, month. */
export function DateBlock({ date, tone = 'default', size = 'md', className }) {
  const { language } = useLocale();
  const parsed = parseLocalDate(date);
  if (!parsed) return null;
  const js = parsed;
  const tag = localeTag[language] || 'en-IN';
  const weekday = js.toLocaleDateString(tag, { weekday: 'short' });
  const month = js.toLocaleDateString(tag, { month: 'short' });
  return (
    <span
      className={clsx(
        'flex shrink-0 flex-col items-center justify-center rounded-md text-center leading-none',
        size === 'sm' ? 'w-11 py-1.5' : 'w-14 py-2',
        tone === 'dark' ? 'bg-white/10 text-white' : tone === 'brand' ? 'bg-brand-50 text-brand-900' : 'bg-paper-sunken text-slate-900',
        className
      )}
    >
      <span className={clsx('text-[0.65rem] font-semibold uppercase', tone === 'dark' ? 'text-white/70' : 'text-slate-500')}>{weekday}</span>
      <span className={clsx('font-display font-semibold', size === 'sm' ? 'mt-0.5 text-lg' : 'mt-1 text-2xl')}>{js.getDate()}</span>
      <span className={clsx('mt-0.5 text-[0.65rem] font-medium', tone === 'dark' ? 'text-white/70' : 'text-slate-500')}>{month}</span>
    </span>
  );
}

/** A row of the next `days` days; dates present in `marked` get a dot. Purely presentational. */
export function DayStrip({ days = 14, marked = [], label }) {
  const { language } = useLocale();
  const tag = localeTag[language] || 'en-IN';
  const set = new Set(marked.map((value) => String(value).slice(0, 10)));
  const start = startOfToday();
  return (
    <ol aria-label={label} className="grid grid-cols-7 gap-1.5">
      {Array.from({ length: days }, (_, i) => {
        const js = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
        const iso = isoDay(js);
        const has = set.has(iso);
        return (
          <li
            key={iso}
            className={clsx(
              'flex flex-col items-center rounded-md border py-1.5 text-center',
              i === 0 ? 'border-brand-200 bg-brand-50' : 'border-transparent',
              has && i !== 0 && 'bg-turmeric-50'
            )}
          >
            <span className="text-[0.62rem] font-semibold uppercase text-slate-500">{js.toLocaleDateString(tag, { weekday: 'narrow' })}</span>
            <span className={clsx('text-sm font-semibold', has ? 'text-slate-950' : 'text-slate-500')}>{js.getDate()}</span>
            <span className={clsx('mt-0.5 h-1.5 w-1.5 rounded-full', has ? 'bg-turmeric-400' : 'bg-transparent')} aria-hidden="true" />
            {has && <span className="sr-only">{js.toLocaleDateString(tag, { day: 'numeric', month: 'long' })}: doctor visit</span>}
          </li>
        );
      })}
    </ol>
  );
}
