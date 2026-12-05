import LocalizedText from '../../components/LocalizedText';
import { apiError } from '../../utils/apiError';
import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { adminGet, downloadFile } from '../../api/admin';
import AdminShell from './AdminShell';
import Badge from '../../components/Badge';
import Button from '../../components/Button';
const config = {
  doctors: { title: 'Doctors', columns: ['name','email','specialization','qualification','experienceYears','medicalCouncilName','medicalCouncilRegistrationNumber','registrationState','verificationStatus','accountStatus','internalRegistrationId','createdAt','verificationSubmittedAt'], filters: ['q','specialization','verificationStatus','accountStatus'], detail: true, export: 'doctors' },
  patients: { title: 'Patients', columns: ['name','email','village','taluka','accountStatus','createdAt'], filters: ['q','accountStatus','village','taluka'], detail: true },
  appointments: { title: 'Appointments', columns: ['id','patient','doctor','internalRegistrationId','specialization','date','time','location','status','createdAt'], filters: ['doctorId','patientId','status','date','from','to','village','taluka','district'], export: 'appointments' },
  schedules: { title: 'Village Schedules', columns: ['doctor','internalRegistrationId','verificationStatus','accountStatus','state','district','taluka','village','date','startTime','endTime'], filters: ['doctorId','date','from','to','state','district','taluka','village','period'] },
  invoices: { title: 'Billing — Payment Status Tracking', columns: ['invoiceNumber','appointmentId','patient','doctor','doctorProviderIdSnapshot','date','amount','paymentStatus','generatedAt'], filters: ['q','doctorId','patientId','from','to','paymentStatus'], detail: true, export: 'billing' },
  'audit-logs': { title: 'Audit Logs', columns: ['createdAt','admin','action','targetType','targetId','description'], filters: ['q','action','from','to','adminId','targetType'] }
};
const options = { verificationStatus: ['pending','verified','rejected'], accountStatus: ['active','suspended'], status: ['booked','completed','cancelled'], paymentStatus: ['unpaid','paid','waived'], period: ['upcoming','past'], targetType: ['doctor','patient','invoice'], action: ['DOCTOR_VERIFIED','DOCTOR_REJECTED','DOCTOR_SUSPENDED','DOCTOR_REACTIVATED','PATIENT_SUSPENDED','PATIENT_REACTIVATED','BILL_STATUS_UPDATED'] };
export const label = key => ({ q: 'Search', internalRegistrationId: 'Arogya Rural Provider ID', doctorProviderIdSnapshot: 'Arogya Rural Provider ID', medicalCouncilRegistrationNumber: 'Claimed medical registration number' }[key] || key.replace(/([A-Z])/g, ' $1').replace(/^./, c => c.toUpperCase()));
export const value = v => v === null || v === undefined || v === '' ? 'Not provided' : String(v);
export default function AdminListPage({ kind }) {
  const c = config[kind];
  const [params, setParams] = useSearchParams();
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const query = params.toString();
  useEffect(() => {
    let active = true; setLoading(true); setError('');
    adminGet(kind, Object.fromEntries(new URLSearchParams(query))).then(data => { if(active) setResult(data); }).catch(e => { if(active) setError(apiError(e, 'Unable to load records.')); }).finally(() => { if(active) setLoading(false); });
    return () => { active = false; };
  }, [kind, query]);
  const change = (key, val) => { const next = new URLSearchParams(params); val ? next.set(key,val) : next.delete(key); if(key !== 'page') next.delete('page'); setParams(next); };
  const exportRows = async () => { try { await downloadFile(`/admin/exports/${c.export}.csv?${params}`, `arogya-${c.export}.csv`); } catch { setError('Export failed. Please retry.'); } };
  return <AdminShell title={c.title}>
    {kind === 'invoices' && <p className="text-slate-600"><LocalizedText text="Track consultation receipts and payments recorded by staff. No online payment collection." /></p>}
    <div className="grid gap-3 rounded-lg border bg-white p-4 sm:grid-cols-2 xl:grid-cols-4">{c.filters.map(key => <label key={key} className="text-sm">{label(key)}{options[key] ? <select className="mt-1 w-full rounded border p-2" value={params.get(key)||''} onChange={e=>change(key,e.target.value)}><option value=""><LocalizedText text="All" /></option>{options[key].map(v=><option key={v}>{v}</option>)}</select> : <input type={['from','to','date'].includes(key)?'date':key.endsWith('Id')?'number':'text'} min="1" className="mt-1 w-full rounded border p-2" value={params.get(key)||''} onChange={e=>change(key,e.target.value)} />}</label>)}<Button variant="secondary" onClick={()=>setParams({})}><LocalizedText text="Clear filters" /></Button>{c.export && <Button variant="secondary" onClick={exportRows}><LocalizedText text="Export filtered CSV" /></Button>}</div>
    {error ? <p role="alert" className="rounded bg-rose-50 p-4 text-rose-700">{error}</p> : loading ? <p role="status"><LocalizedText text="Loading records…" /></p> : !result?.items.length ? <p className="rounded border bg-white p-6"><LocalizedText text="No" /> {kind === 'invoices' ? 'billing records' : kind} match these filters.</p> : <div className="overflow-auto rounded-lg border bg-white"><table className="w-full text-left text-sm"><thead className="bg-slate-50"><tr>{c.columns.map(k=><th key={k} className="whitespace-nowrap p-3">{label(k)}</th>)}{c.detail && <th className="p-3"><LocalizedText text="Review" /></th>}</tr></thead><tbody>{result.items.map(row=><tr key={row.id} className="border-t">{c.columns.map(k=><td key={k} className="max-w-xs p-3">{k.toLowerCase().includes('status') ? <Badge label={value(row[k])} variant={row[k]} /> : value(row[k])}</td>)}{c.detail && <td className="p-3"><Link className="font-semibold text-brand-700 underline" to={`/admin/${kind}/${row.id}`}><LocalizedText text="Open" /></Link></td>}</tr>)}</tbody></table></div>}
    {!loading && !error && result && <div className="flex items-center justify-between"><Button variant="secondary" disabled={result.page<=1} onClick={()=>change('page',String(result.page-1))}><LocalizedText text="Previous" /></Button><p>{result.total} records · Page {result.page} of {Math.max(1,result.totalPages)}</p><Button variant="secondary" disabled={result.page>=result.totalPages} onClick={()=>change('page',String(result.page+1))}><LocalizedText text="Next" /></Button></div>}
  </AdminShell>;
}
