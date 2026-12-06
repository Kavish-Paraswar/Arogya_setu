import React from 'react';
import LocalizedText from './LocalizedText';

const SERIES = [
  { key: 'completed', label: 'Completed', color: '#0f766e' },
  { key: 'booked', label: 'Booked', color: '#d97706' },
  { key: 'cancelled', label: 'Cancelled', color: '#be123c' }
];

/** Hand-drawn SVG stacked bars of weekly appointments, with a table for screen readers. */
export default function TrendChart({ trends, title = 'Appointments per week' }) {
  const weeks = trends?.weeks || [];
  if (!weeks.length) return null;
  const totals = weeks.map((_, i) => SERIES.reduce((sum, s) => sum + Number(trends[s.key]?.[i] || 0), 0));
  const max = Math.max(...totals, 1);
  const width = 640, height = 200, pad = { left: 32, right: 8, top: 10, bottom: 28 };
  const plotH = height - pad.top - pad.bottom;
  const slot = (width - pad.left - pad.right) / weeks.length;
  const bar = Math.max(6, slot * 0.6);
  const y = (v) => pad.top + plotH - (v / max) * plotH;

  return (
    <section className="rounded-lg border bg-white p-5" aria-label={title}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold"><LocalizedText text={title} /></h2>
        <ul className="flex gap-3 text-xs text-slate-600">
          {SERIES.map((s) => (
            <li key={s.key} className="flex items-center gap-1">
              <span className="inline-block h-2.5 w-2.5 rounded-sm" style={{ background: s.color }} aria-hidden="true" />
              <LocalizedText text={s.label} />
            </li>
          ))}
        </ul>
      </div>
      <svg viewBox={`0 0 ${width} ${height}`} className="mt-3 h-auto w-full" aria-hidden="true">
        {[0, 0.5, 1].map((f) => (
          <g key={f}>
            <line x1={pad.left} x2={width - pad.right} y1={y(max * f)} y2={y(max * f)} stroke="#e2e8f0" />
            <text x={pad.left - 4} y={y(max * f) + 4} textAnchor="end" fontSize="10" fill="#64748b">{Math.round(max * f)}</text>
          </g>
        ))}
        {weeks.map((week, i) => {
          let base = 0;
          const x = pad.left + i * slot + (slot - bar) / 2;
          return (
            <g key={week}>
              {SERIES.map((s) => {
                const v = Number(trends[s.key]?.[i] || 0);
                if (!v) return null;
                const top = y(base + v), h = y(base) - top;
                base += v;
                return <rect key={s.key} x={x} y={top} width={bar} height={h} fill={s.color} rx="1.5" />;
              })}
              {i % 2 === 0 && <text x={x + bar / 2} y={height - 10} textAnchor="middle" fontSize="10" fill="#64748b">{week.slice(5)}</text>}
            </g>
          );
        })}
      </svg>
      <table className="sr-only">
        <caption>{title}</caption>
        <thead><tr><th>Week starting</th>{SERIES.map((s) => <th key={s.key}>{s.label}</th>)}</tr></thead>
        <tbody>{weeks.map((week, i) => (
          <tr key={week}><td>{week}</td>{SERIES.map((s) => <td key={s.key}>{Number(trends[s.key]?.[i] || 0)}</td>)}</tr>
        ))}</tbody>
      </table>
    </section>
  );
}
