import React, { useEffect, useState } from 'react';
import LocalizedText from './LocalizedText';
import Sparkline from './Sparkline';
import { adminGet } from '../api/admin';
import { useFeatures } from '../state/useFeatures';
import { apiError } from '../utils/apiError';

function useInsight(enabled, path, params) {
  const [state, setState] = useState({ data: null, error: '' });
  const key = JSON.stringify(params || {});
  useEffect(() => {
    if (!enabled) return undefined;
    let active = true;
    setState({ data: null, error: '' });
    adminGet(path, params)
      .then((data) => { if (active) setState({ data, error: '' }); })
      .catch((e) => { if (active) setState({ data: null, error: apiError(e, 'Unable to load this insight.') }); });
    return () => { active = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled, path, key]);
  return state;
}

function Panel({ title, state, children }) {
  return (
    <section className="rounded-lg border bg-white p-5" aria-label={title}>
      <h2 className="text-lg font-semibold"><LocalizedText text={title} /></h2>
      {state.error ? <p role="alert" className="mt-2 text-sm text-rose-700">{state.error}</p>
        : !state.data ? <p className="mt-2 text-sm text-slate-500"><LocalizedText text="Loading..." /></p>
          : <>{children(state.data)}<p className="mt-3 text-xs text-slate-500">{state.data.note}</p></>}
    </section>
  );
}

const levelStyle = { HIGH: 'text-rose-700', MEDIUM: 'text-amber-700', LOW: 'text-slate-600' };

/** Opt-in, read-only admin insights. Renders nothing while every flag is off. */
export default function AdminInsights() {
  const features = useFeatures();
  const noShow = useInsight(Boolean(features.noShow), 'insights/no-show');
  const forecast = useInsight(Boolean(features.demandForecast), 'forecast/villages', { weeks: 4 });
  const trends = useInsight(Boolean(features.triageTrends), 'insights/triage-trends', { weeks: 12 });
  if (!features.noShow && !features.demandForecast && !features.triageTrends) return null;

  return (
    <div className="grid gap-4">
      {features.demandForecast && (
        <Panel title="Village demand forecast" state={forecast}>
          {(data) => data.villages.length === 0 ? <p className="mt-2 text-slate-500"><LocalizedText text="No appointment history yet." /></p> : (
            <div className="mt-3 overflow-x-auto">
              <table className="min-w-full text-sm">
                <thead><tr className="text-left text-slate-500">
                  <th className="py-1 pr-4"><LocalizedText text="Village" /></th>
                  <th className="py-1 pr-4"><LocalizedText text="Last 12 weeks" /></th>
                  {data.villages[0].forecast.map((week) => <th key={week.weekStart} className="py-1 pr-4">{week.weekStart}</th>)}
                </tr></thead>
                <tbody>{data.villages.map((village) => (
                  <tr key={village.village} className="border-t">
                    <td className="py-2 pr-4 font-medium">{village.village}</td>
                    <td className="py-2 pr-4"><Sparkline values={village.history} label={`${village.village}: weekly appointments`} /></td>
                    {village.forecast.map((week) => (
                      <td key={week.weekStart} className={`py-2 pr-4 ${week.overCapacity ? 'font-semibold text-rose-700' : ''}`}
                        title={week.overCapacity ? 'Expected demand is above published slots' : undefined}>
                        {week.expected} / {week.slots}
                      </td>
                    ))}
                  </tr>
                ))}</tbody>
              </table>
              <p className="mt-2 text-xs text-slate-500"><LocalizedText text="Each week shows expected appointments / published slots. Red means demand is likely above capacity." /></p>
            </div>
          )}
        </Panel>
      )}

      {features.noShow && (
        <Panel title="Upcoming appointments at risk of being missed" state={noShow}>
          {(data) => data.items.length === 0 ? <p className="mt-2 text-slate-500"><LocalizedText text="No booked appointments in the next 14 days." /></p> : (
            <div className="mt-3 overflow-x-auto">
              <p className="text-xs text-slate-500">{data.method === 'logistic_regression' ? `Model trained on ${data.trainedOn} past appointments.` : `Simple rules (only ${data.trainedOn} past appointments to learn from).`}</p>
              <table className="mt-2 min-w-full text-sm">
                <thead><tr className="text-left text-slate-500">
                  <th className="py-1 pr-4"><LocalizedText text="Appointment" /></th><th className="py-1 pr-4"><LocalizedText text="Date" /></th>
                  <th className="py-1 pr-4"><LocalizedText text="Doctor" /></th><th className="py-1 pr-4"><LocalizedText text="Village" /></th>
                  <th className="py-1 pr-4"><LocalizedText text="Risk" /></th>
                </tr></thead>
                <tbody>{data.items.map((item) => (
                  <tr key={item.appointmentId} className="border-t">
                    <td className="py-2 pr-4">#{item.appointmentId}</td>
                    <td className="py-2 pr-4">{item.date} {item.time || ''}</td>
                    <td className="py-2 pr-4">{item.doctor}</td>
                    <td className="py-2 pr-4">{item.village}</td>
                    <td className={`py-2 pr-4 font-semibold ${levelStyle[item.level] || ''}`}>{Math.round(item.risk * 100)}% · {item.level}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </Panel>
      )}

      {features.triageTrends && (
        <Panel title="Symptom check trends" state={trends}>
          {(data) => data.groups.length === 0 ? <p className="mt-2 text-slate-500"><LocalizedText text="No symptom checks recorded yet." /></p> : (
            <div className="mt-3 overflow-x-auto">
              <p className="text-sm text-slate-600">{Object.entries(data.urgencyTotals).map(([urgency, count]) => `${urgency}: ${count}`).join(' · ')}</p>
              <table className="mt-2 min-w-full text-sm">
                <thead><tr className="text-left text-slate-500">
                  <th className="py-1 pr-4"><LocalizedText text="Village" /></th><th className="py-1 pr-4"><LocalizedText text="Specialization" /></th>
                  <th className="py-1 pr-4"><LocalizedText text="Trend" /></th><th className="py-1 pr-4"><LocalizedText text="Last week" /></th>
                  <th className="py-1 pr-4"><LocalizedText text="Usual" /></th>
                </tr></thead>
                <tbody>{data.groups.map((group) => (
                  <tr key={`${group.village}|${group.specialization}`} className={`border-t ${group.alert ? 'bg-amber-50' : ''}`}>
                    <td className="py-2 pr-4 font-medium">{group.village}</td>
                    <td className="py-2 pr-4">{group.specialization}</td>
                    <td className="py-2 pr-4"><Sparkline values={group.counts} label={`${group.village} ${group.specialization}: weekly symptom checks`} className={group.alert ? 'text-amber-600' : 'text-brand-700'} /></td>
                    <td className="py-2 pr-4">{group.latest}{group.alert && <span className="ml-2 rounded bg-amber-100 px-1.5 py-0.5 text-xs font-semibold text-amber-800">Unusual</span>}</td>
                    <td className="py-2 pr-4">{group.baselineMean}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </Panel>
      )}
    </div>
  );
}
