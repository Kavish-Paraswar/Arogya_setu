import LocalizedText from '../../components/LocalizedText';
import { apiError } from '../../utils/apiError';
import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import Badge from '../../components/Badge';
import Button from '../../components/Button';
import EmptyState from '../../components/EmptyState';
import { SkeletonCard } from '../../components/LoadingState';
import { useLocale } from '../../state/LocaleContext';
import { adminGet } from '../../api/admin';
import AdminShell from './AdminShell';
import { label, value } from './AdminListPage';
import StatCard from '../../components/StatCard';
import AdminInsights from '../../components/AdminInsights';
import TrendChart from '../../components/TrendChart';
const summaryPath = key => {
  if (key.endsWith('Rate') || key === 'rateDenominator') return 'appointments';
  if (key === 'pendingOverSevenDays') return 'doctors?verificationStatus=pending';
  if (key === 'totalMedicalRecords' || key === 'medicalRecordsInRange') return 'reports';
  if (key === 'suspendedAccounts') return 'doctors?accountStatus=suspended';
  if (key === 'doctorsWithSchedules') return 'schedules';
  if (key.includes('Patients')) return 'patients' + (key === 'activePatients' ? '?accountStatus=active' : '');
  if (key.includes('Doctors')) return 'doctors' + (['pendingDoctors','verifiedDoctors','rejectedDoctors'].includes(key) ? '?verificationStatus=' + key.replace('Doctors','') : '');
  if (key.includes('Appointments')) return 'appointments?status=' + key.replace('Appointments','');
  if (key.includes('Schedules')) return 'schedules?period=upcoming';
  return 'invoices' + (/^(paid|unpaid|waived)/.test(key) ? '?paymentStatus=' + key.replace(/(Bills|Amount)/,'') : '');
};
export default function AdminOverviewPage({ reports=false }) {
  const { translate } = useLocale();
  const [data,setData]=useState(null), [recent,setRecent]=useState(null), [error,setError]=useState(''), [from,setFrom]=useState(''), [to,setTo]=useState('');
  useEffect(()=>{ let active=true; setData(null);setError('');
    Promise.all([adminGet(reports?'reports/summary':'dashboard',{from,to}), ...(reports?[]:[Promise.all([adminGet('doctors',{limit:5}),adminGet('doctors',{verificationStatus:'pending',limit:5}),adminGet('appointments',{date:new Date(Date.now() - new Date().getTimezoneOffset()*60000).toISOString().slice(0,10),limit:5}),adminGet('schedules',{period:'upcoming',limit:5}),adminGet('audit-logs',{limit:5})])])]).then(([summary,lists])=>{if(active){setData(summary);setRecent(lists);}}).catch(e=>{if(active)setError(apiError(e, 'Unable to load administration summary.'));}); return()=>{active=false;};
  },[reports,from,to]);
  return <AdminShell title={reports?'Reports':'Administration Overview'}>
    {reports && <section aria-label={translate('Date range')} className="flex flex-wrap items-end gap-3 rounded-panel border border-line bg-white p-4"><label className="text-sm font-medium text-slate-700"><LocalizedText text="From" /><input className="field-control mt-1.5 h-10 w-44" type="date" value={from} onChange={e=>setFrom(e.target.value)} /></label><label className="text-sm font-medium text-slate-700"><LocalizedText text="To" /><input className="field-control mt-1.5 h-10 w-44" type="date" value={to} onChange={e=>setTo(e.target.value)} /></label>{(from||to)&&<Button variant="ghost" size="sm" onClick={()=>{setFrom('');setTo('');}}><LocalizedText text="Clear dates" /></Button>}</section>}
    {error ? <p role="alert" className="rounded-lg border border-danger-600/20 bg-danger-50 p-4 text-sm text-danger-700">{error}</p> : !data ? <div role="status" aria-label={translate('Loading summary…')} className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">{Array.from({length:8},(_,i)=><SkeletonCard key={i} className="h-[112px]" />)}</div> : <>
      <div className="grid grid-cols-2 gap-2.5 sm:gap-3 md:grid-cols-3 xl:grid-cols-4">{Object.entries(data).filter(([,v])=>typeof v==='number').map(([key,v])=><StatCard key={key} to={`/admin/${summaryPath(key)}`} label={<LocalizedText text={label(key)} />} value={key.endsWith('Rate')?`${v.toFixed(1)}%`:key.endsWith('Amount')?`₹${v.toFixed(2)}`:v} />)}</div>
      {data.trends && <TrendChart trends={data.trends} />}
      {data.metricNotes && <p className="text-sm text-slate-500">{data.metricNotes}</p>}
      <div className={`grid gap-4 ${reports?'xl:grid-cols-2':''}`}>
        <section className="rounded-panel border border-line bg-white p-5"><h2 className="mb-4 text-lg font-semibold text-slate-950"><LocalizedText text="Specialization summary" /></h2>{data.bySpecialization.length ? <BarList rows={data.bySpecialization.map(s=>({key:s.name,label:s.name,value:s.doctors,suffix:'doctors'}))} /> : <EmptyState title="No doctors registered." />}</section>
        {reports && <section className="rounded-panel border border-line bg-white p-5"><h2 className="mb-4 text-lg font-semibold text-slate-950"><LocalizedText text="Village schedule counts" /></h2>{data.byVillage?.length ? <BarList rows={data.byVillage.map((v,i)=>({key:i,label:v.village || 'Not provided',value:v.schedules}))} /> : <EmptyState motif="village" title="No schedules match this period." />}<p className="mt-4 text-xs leading-5 text-slate-500">Account totals use registration dates; appointments and invoices use consultation dates; schedules use visit dates. Total medical records is all-time; medical records in range use visit dates.</p></section>}
      </div>
      {reports && <AdminInsights />}
      {recent && <div className="grid gap-4 xl:grid-cols-2">{[['Recent Doctor Registrations','doctors'],['Pending Verification Queue','doctors?verificationStatus=pending'],["Today’s Appointments",'appointments'],['Upcoming Village Schedules','schedules'],['Recent Admin Actions','audit-logs']].map(([title,path],index)=><section key={title} className={`rounded-panel border border-line bg-white p-5 ${index===4?'xl:col-span-2':''}`}><div className="flex items-center justify-between gap-3"><h2 className="text-base font-semibold text-slate-950"><Link className="hover:text-brand-700 hover:underline" to={`/admin/${path}`}><LocalizedText text={title} /></Link></h2><Link to={`/admin/${path}`} className="inline-flex min-h-[32px] shrink-0 items-center gap-1 text-sm font-semibold text-brand-700 hover:underline"><LocalizedText text="View all" /><ArrowRight size={14} aria-hidden="true" /></Link></div>{recent[index].items.length ? <ul className="mt-3 divide-y divide-line">{recent[index].items.map(row=><li key={row.id} className="flex flex-wrap items-center gap-x-2 gap-y-1 py-2.5 text-sm"><span className="min-w-0 flex-1 truncate font-medium text-slate-900">{value(row.name || row.description || row.doctor)}</span>{row.date && <span className="text-slate-500 tabular-nums">{row.date}</span>}{row.status && <Badge label={row.status} variant={row.status} />}</li>)}</ul> : <p className="mt-3 text-sm text-slate-500"><LocalizedText text="No activity to display." /></p>}</section>)}</div>}
    </>}
  </AdminShell>;
}

/** Horizontal bars for small categorical counts; the numbers stay visible as text. */
function BarList({ rows }) {
  const max = Math.max(1, ...rows.map(r => Number(r.value) || 0));
  return <ul className="space-y-2.5">{rows.map(r => <li key={r.key} className="grid grid-cols-[minmax(0,10rem)_1fr_auto] items-center gap-3 text-sm"><span className="truncate text-slate-700">{r.label === 'Not provided' ? <LocalizedText text={r.label} /> : r.label}</span><span className="h-2 overflow-hidden rounded-full bg-paper-sunken" aria-hidden="true"><span className="block h-full rounded-full bg-brand-500" style={{ width: `${Math.max(4, (Number(r.value) || 0) / max * 100)}%` }} /></span><span className="tabular-nums font-semibold text-slate-900">{r.value}{r.suffix && <span className="sr-only"> <LocalizedText text={r.suffix} /></span>}</span></li>)}</ul>;
}
