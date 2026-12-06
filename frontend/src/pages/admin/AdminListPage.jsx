import LocalizedText from '../../components/LocalizedText';
import { apiError } from '../../utils/apiError';
import React, { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { adminGet, downloadFile } from '../../api/admin';
import AdminShell from './AdminShell';
import Badge from '../../components/Badge';
import Button from '../../components/Button';
import EmptyState from '../../components/EmptyState';
import { SkeletonTable } from '../../components/LoadingState';
import { useSlashFocus } from '../../components/useSlashFocus';
import { useLocale } from '../../state/LocaleContext';
import { ChevronLeft, ChevronRight, Download, Search, X } from 'lucide-react';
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
  const { translate } = useLocale();
  const [params, setParams] = useSearchParams();
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const searchInput = useRef(null);
  useSlashFocus(searchInput);
  const query = params.toString();
  useEffect(() => {
    let active = true; setLoading(true); setError('');
    adminGet(kind, Object.fromEntries(new URLSearchParams(query))).then(data => { if(active) setResult(data); }).catch(e => { if(active) setError(apiError(e, 'Unable to load records.')); }).finally(() => { if(active) setLoading(false); });
    return () => { active = false; };
  }, [kind, query]);
  const change = (key, val) => { const next = new URLSearchParams(params); val ? next.set(key,val) : next.delete(key); if(key !== 'page') next.delete('page'); setParams(next); };
  const exportRows = async () => { try { await downloadFile(`/admin/exports/${c.export}.csv?${params}`, `arogya-${c.export}.csv`); } catch { setError('Export failed. Please retry.'); } };
  const active = c.filters.filter(key => params.get(key));
  return <AdminShell title={c.title}>
    {kind === 'invoices' && <p className="text-sm text-slate-600"><LocalizedText text="Track consultation receipts and payments recorded by staff. No online payment collection." /></p>}
    <section aria-label={translate('Filters')} className="rounded-panel border border-line bg-white p-4 sm:p-5">
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">{c.filters.map(key => <label key={key} className="text-sm font-medium text-slate-700"><LocalizedText text={label(key)} />{options[key] ? <select className="field-control mt-1.5 h-10" value={params.get(key)||''} onChange={e=>change(key,e.target.value)}><option value=""><LocalizedText text="All" /></option>{options[key].map(v=><option key={v}>{v}</option>)}</select> : key === 'q' ? <span className="relative mt-1.5 block"><Search size={15} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" aria-hidden="true" /><input ref={searchInput} type="text" aria-keyshortcuts="/" className="field-control h-10 pl-9 pr-9" value={params.get(key)||''} onChange={e=>change(key,e.target.value)} /><span className="kbd pointer-events-none absolute right-2.5 top-1/2 hidden -translate-y-1/2 sm:inline-flex" aria-hidden="true">/</span></span> : <input type={['from','to','date'].includes(key)?'date':key.endsWith('Id')?'number':'text'} min="1" className="field-control mt-1.5 h-10" value={params.get(key)||''} onChange={e=>change(key,e.target.value)} />}</label>)}</div>
      <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-line pt-4">
        {active.length ? <ul className="flex flex-1 flex-wrap items-center gap-2" aria-label={translate('Active filters')}>{active.map(key => <li key={key}><button type="button" onClick={()=>change(key,'')} className="inline-flex min-h-[32px] items-center gap-1.5 rounded-full border border-brand-200 bg-brand-50 px-3 text-xs font-semibold text-brand-800 hover:border-brand-400"><LocalizedText text={label(key)} />: {params.get(key)}<X size={13} aria-hidden="true" /><span className="sr-only"><LocalizedText text="Remove filter" /></span></button></li>)}</ul> : <p className="flex-1 text-sm text-slate-500"><LocalizedText text="No filters applied." /></p>}
        <Button variant="ghost" size="sm" onClick={()=>setParams({})}><LocalizedText text="Clear filters" /></Button>
        {c.export && <Button variant="secondary" size="sm" onClick={exportRows}><Download size={15} aria-hidden="true" /><LocalizedText text="Export filtered CSV" /></Button>}
      </div>
    </section>
    {error ? <p role="alert" className="rounded-lg border border-danger-600/20 bg-danger-50 p-4 text-sm text-danger-700">{error}</p> : loading ? <SkeletonTable rows={6} columns={Math.min(6, c.columns.length)} label="Loading records…" /> : !result?.items.length ? <EmptyState icon={Search} title={`${translate('No')} ${kind === 'invoices' ? 'billing records' : kind} match these filters.`} text="Try removing a filter or clearing them all." action={active.length ? <Button variant="secondary" size="sm" onClick={()=>setParams({})}><LocalizedText text="Clear filters" /></Button> : null} /> : <div className="relative max-h-[70vh] overflow-auto rounded-panel border border-line bg-white"><table className="w-full text-left text-sm"><thead className="sticky top-0 z-10 bg-paper-sunken text-xs uppercase tracking-wide text-slate-600"><tr>{c.columns.map(k=><th key={k} scope="col" className="whitespace-nowrap px-3 py-2.5 font-semibold"><LocalizedText text={label(k)} /></th>)}{c.detail && <th scope="col" className="px-3 py-2.5 font-semibold"><LocalizedText text="Review" /></th>}</tr></thead><tbody className="divide-y divide-line">{result.items.map(row=><tr key={row.id} className="hover:bg-paper/70">{c.columns.map(k=><td key={k} className={`max-w-xs px-3 py-3 align-top text-slate-800 ${nowrap.has(k)?'whitespace-nowrap':'min-w-[7rem]'}`}>{k.toLowerCase().includes('status') ? <Badge label={value(row[k])} variant={row[k]} /> : <Cell value={row[k]} />}</td>)}{c.detail && <td className="px-3 py-3 align-top"><Link className="inline-flex min-h-[32px] items-center rounded-md px-2 font-semibold text-brand-700 underline-offset-2 hover:bg-brand-50 hover:underline" to={`/admin/${kind}/${row.id}`}><LocalizedText text="Open" /></Link></td>}</tr>)}</tbody></table></div>}
    {!loading && !error && result && <nav aria-label={translate('Pagination')} className="flex flex-wrap items-center justify-between gap-3"><Button variant="secondary" size="sm" disabled={result.page<=1} onClick={()=>change('page',String(result.page-1))}><ChevronLeft size={15} aria-hidden="true" /><LocalizedText text="Previous" /></Button><p className="text-sm text-slate-600 tabular-nums">{result.total} <LocalizedText text="records" /> · <LocalizedText text="Page" /> {result.page} / {Math.max(1,result.totalPages)}</p><Button variant="secondary" size="sm" disabled={result.page>=result.totalPages} onClick={()=>change('page',String(result.page+1))}><LocalizedText text="Next" /><ChevronRight size={15} aria-hidden="true" /></Button></nav>}
  </AdminShell>;
}

// Short values that read badly when wrapped (names, emails, dates, money).
const nowrap = new Set(['id','name','email','patient','doctor','date','time','startTime','endTime','createdAt','generatedAt','verificationSubmittedAt','invoiceNumber','appointmentId','amount','experienceYears','targetId']);

/** Table cell: empty values show a quiet dash, with the full wording kept for screen readers. */
function Cell({ value: v }) {
  if (v === null || v === undefined || v === '') return <><span aria-hidden="true" className="text-slate-400">—</span><span className="sr-only"><LocalizedText text="Not provided" /></span></>;
  return <span className="break-words">{String(v)}</span>;
}
