import LocalizedText from '../components/LocalizedText';
import { useLocale } from '../state/LocaleContext';
import React,{useEffect,useState} from 'react';
import api from '../api/client';
import {apiError} from '../utils/apiError';
import DashboardLayout from '../layouts/DashboardLayout';
import Button from '../components/Button';
import Badge from '../components/Badge';
import EmptyState from '../components/EmptyState';
import { SkeletonList } from '../components/LoadingState';
import { Printer, ReceiptText } from 'lucide-react';
import {formatCurrency,formatDate} from '../utils/formatters';
export default function ReceiptsPage(){
  const { translate } = useLocale();
 const [page,setPage]=useState(1),[result,setResult]=useState(null),[receipt,setReceipt]=useState(null),[error,setError]=useState(''),[retry,setRetry]=useState(0);
 useEffect(()=>{let active=true;setResult(null);setError('');api.get('/receipts',{params:{page}}).then(r=>{if(active)setResult(r.data);}).catch(e=>{if(active)setError(apiError(e));});return()=>{active=false;};},[page,retry]);
 const open=async id=>{try{setReceipt((await api.get('/receipts/'+id)).data);}catch(e){setError(apiError(e));}};
 return <DashboardLayout role="patient" title="Consultation receipts" subtitle="Your consultation invoices and recorded payment status">
 {error?<div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-danger-600/20 bg-danger-50 p-4 text-sm text-danger-700">{error}<Button variant="secondary" size="sm" onClick={()=>setRetry(retry+1)}><LocalizedText text="Retry" /></Button></div>
 :!result?<SkeletonList rows={3} label="Loading receipts…" />
 :<>
  {result.items.length?<ul className="grid gap-3 md:grid-cols-2">{result.items.map(i=><li key={i.id} className="flex flex-col gap-3 rounded-lg border border-line bg-white p-4">
   <div className="flex items-start justify-between gap-3">
    <div className="min-w-0"><p className="text-xs font-semibold uppercase tracking-[0.1em] text-slate-500">{i.invoiceNumber}</p><p className="mt-1 truncate text-sm font-semibold text-slate-900">{i.doctor}</p><p className="text-xs text-slate-500">{formatDate(i.date)}</p></div>
    <Badge label={i.paymentStatus} variant={i.paymentStatus} />
   </div>
   <div className="flex items-end justify-between gap-3 border-t border-dashed border-line pt-3">
    <p className="font-display text-2xl font-semibold text-slate-950">{formatCurrency(i.amount)}</p>
    <Button size="sm" variant="secondary" icon={ReceiptText} onClick={()=>open(i.id)}><LocalizedText text="View receipt" /></Button>
   </div>
  </li>)}</ul>:<EmptyState icon={ReceiptText} title="No consultation receipts yet." text="Receipts appear after a completed consultation is billed." />}
  <nav aria-label={translate('Pagination')} className="flex items-center justify-between gap-3"><Button variant="secondary" size="sm" disabled={page===1} onClick={()=>setPage(page-1)}><LocalizedText text="Previous" /></Button><span className="text-sm text-slate-600">{page} / {Math.max(1,result.totalPages)}</span><Button variant="secondary" size="sm" disabled={page>=result.totalPages} onClick={()=>setPage(page+1)}><LocalizedText text="Next" /></Button></nav>
 </>}
 {receipt&&<section id="admin-receipt" className="space-y-4 rounded-panel border border-line bg-white p-5 sm:p-7">
  <div className="flex flex-wrap items-start justify-between gap-3 border-b border-line pb-4"><div><p className="eyebrow">Arogya Rural</p><h2 className="mt-1 font-display text-2xl font-semibold text-slate-950">Arogya Rural — Consultation {receipt.paymentStatus==='paid'?'Receipt':'Invoice'}</h2></div>{receipt.paymentStatus&&<Badge label={receipt.paymentStatus} variant={receipt.paymentStatus} />}</div>
  {receipt.paymentStatus!=='paid'&&<p className="rounded-md bg-warning-50 p-3 text-sm text-warning-700"><LocalizedText text="This invoice is not proof of payment." /></p>}
  <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">{Object.entries(receipt).map(([key,v])=><div key={key} className="border-b border-line/70 pb-2"><dt className="text-xs text-slate-500">{key==='doctorProviderIdSnapshot'?'Arogya Rural Provider ID':key.replace(/([A-Z])/g,' $1')}</dt><dd className="break-words text-sm font-medium text-slate-900">{v??'Not provided'}</dd></div>)}</dl>
  <p className="text-sm text-slate-500">Provider ID is an internal platform identifier, not a government medical licence.</p>
  <div className="print:hidden"><Button icon={Printer} onClick={()=>window.print()}><LocalizedText text="Print / Save as PDF" /></Button></div>
 </section>}
 </DashboardLayout>;
}
