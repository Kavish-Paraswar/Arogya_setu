import LocalizedText from '../../components/LocalizedText';
import { apiError } from '../../utils/apiError';
import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Activity } from 'lucide-react';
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
  const [data,setData]=useState(null), [recent,setRecent]=useState(null), [error,setError]=useState(''), [from,setFrom]=useState(''), [to,setTo]=useState('');
  useEffect(()=>{ let active=true; setData(null);setError('');
    Promise.all([adminGet(reports?'reports/summary':'dashboard',{from,to}), ...(reports?[]:[Promise.all([adminGet('doctors',{limit:5}),adminGet('doctors',{verificationStatus:'pending',limit:5}),adminGet('appointments',{date:new Date(Date.now() - new Date().getTimezoneOffset()*60000).toISOString().slice(0,10),limit:5}),adminGet('schedules',{period:'upcoming',limit:5}),adminGet('audit-logs',{limit:5})])])]).then(([summary,lists])=>{if(active){setData(summary);setRecent(lists);}}).catch(e=>{if(active)setError(apiError(e, 'Unable to load administration summary.'));}); return()=>{active=false;};
  },[reports,from,to]);
  return <AdminShell title={reports?'Reports':'Administration Overview'}>
    {reports && <div className="flex gap-4"><label><LocalizedText text="From" /><input className="block rounded border p-2" type="date" value={from} onChange={e=>setFrom(e.target.value)} /></label><label><LocalizedText text="To" /><input className="block rounded border p-2" type="date" value={to} onChange={e=>setTo(e.target.value)} /></label></div>}
    {error ? <p role="alert" className="rounded bg-rose-50 p-4 text-rose-700">{error}</p> : !data ? <p><LocalizedText text="Loading summary…" /></p> : <>
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">{Object.entries(data).filter(([,v])=>typeof v==='number').map(([key,v])=><Link key={key} to={`/admin/${summaryPath(key)}`}><StatCard icon={Activity} label={label(key)} value={key.endsWith('Rate')?`${v.toFixed(1)}%`:key.endsWith('Amount')?`₹${v.toFixed(2)}`:v} /></Link>)}</div>
      {data.trends && <TrendChart trends={data.trends} />}
      <p className="text-sm text-slate-600">{data.metricNotes}</p><section className="rounded-lg border bg-white p-5"><h2 className="mb-3 text-lg font-semibold"><LocalizedText text="Specialization summary" /></h2>{data.bySpecialization.length ? data.bySpecialization.map(s=><p key={s.name}>{s.name}: {s.doctors} doctors</p>) : <p><LocalizedText text="No doctors registered." /></p>}</section>
      {reports && <section className="rounded-lg border bg-white p-5"><h2 className="text-lg font-semibold"><LocalizedText text="Village schedule counts" /></h2>{data.byVillage?.length ? data.byVillage.map((v,i)=><p key={i}>{v.village || 'Not provided'}: {v.schedules}</p>) : <p><LocalizedText text="No schedules match this period." /></p>}<p className="mt-3 text-sm text-slate-500">Account totals use registration dates; appointments and invoices use consultation dates; schedules use visit dates. Total medical records is all-time; medical records in range use visit dates.</p></section>}
      {reports && <AdminInsights />}
      {recent && <div className="grid gap-4 xl:grid-cols-2">{[['Recent Doctor Registrations','doctors'],['Pending Verification Queue','doctors?verificationStatus=pending'],["Today’s Appointments",'appointments'],['Upcoming Village Schedules','schedules'],['Recent Admin Actions','audit-logs']].map(([title,path],index)=><section key={title} className="rounded-lg border bg-white p-5"><Link className="text-lg font-semibold text-brand-700 underline" to={`/admin/${path}`}>{title}</Link>{recent[index].items.length ? recent[index].items.map(row=><p key={row.id} className="mt-3 border-t pt-3">{value(row.name || row.description || row.doctor)} {row.date && `· ${row.date}`} {row.status && `· ${row.status}`}</p>) : <p className="mt-3 text-slate-500"><LocalizedText text="No activity to display." /></p>}</section>)}</div>}
    </>}
  </AdminShell>;
}
