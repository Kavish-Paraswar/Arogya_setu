import LocalizedText from '../components/LocalizedText';
import React,{useEffect,useState} from 'react';
import api from '../api/client';
import {apiError} from '../utils/apiError';
import DashboardLayout from '../layouts/DashboardLayout';
import Button from '../components/Button';
import {formatCurrency,formatDate} from '../utils/formatters';
export default function ReceiptsPage(){
 const [page,setPage]=useState(1),[result,setResult]=useState(null),[receipt,setReceipt]=useState(null),[error,setError]=useState(''),[retry,setRetry]=useState(0);
 useEffect(()=>{let active=true;setResult(null);setError('');api.get('/receipts',{params:{page}}).then(r=>{if(active)setResult(r.data);}).catch(e=>{if(active)setError(apiError(e));});return()=>{active=false;};},[page,retry]);
 const open=async id=>{try{setReceipt((await api.get('/receipts/'+id)).data);}catch(e){setError(apiError(e));}};
 return <DashboardLayout role="patient" title="Consultation receipts" subtitle="Your consultation invoices and recorded payment status">
 {error?<div role="alert">{error}<Button onClick={()=>setRetry(retry+1)}><LocalizedText text="Retry" /></Button></div>:!result?<p role="status"><LocalizedText text="Loading receipts…" /></p>:<><div className="space-y-3">{result.items.length?result.items.map(i=><div key={i.id} className="flex flex-wrap items-center justify-between gap-3 rounded border bg-white p-4"><div><p className="font-semibold">{i.invoiceNumber}</p><p>{i.doctor} · {formatDate(i.date)} · {formatCurrency(i.amount)} · {i.paymentStatus}</p></div><Button onClick={()=>open(i.id)}><LocalizedText text="View receipt" /></Button></div>):<p><LocalizedText text="No consultation receipts yet." /></p>}</div><div className="flex justify-between"><Button disabled={page===1} onClick={()=>setPage(page-1)}><LocalizedText text="Previous" /></Button><span>{page} / {Math.max(1,result.totalPages)}</span><Button disabled={page>=result.totalPages} onClick={()=>setPage(page+1)}><LocalizedText text="Next" /></Button></div></>}
 {receipt&&<section id="admin-receipt" className="space-y-3 rounded border bg-white p-5"><h2 className="text-xl font-semibold">Arogya Rural — Consultation {receipt.paymentStatus==='paid'?'Receipt':'Invoice'}</h2>{receipt.paymentStatus!=='paid'&&<p><LocalizedText text="This invoice is not proof of payment." /></p>}<dl className="grid gap-3 sm:grid-cols-2">{Object.entries(receipt).map(([key,v])=><div key={key}><dt className="text-slate-500">{key==='doctorProviderIdSnapshot'?'Arogya Rural Provider ID':key.replace(/([A-Z])/g,' $1')}</dt><dd>{v??'Not provided'}</dd></div>)}</dl><p className="text-sm">Provider ID is an internal platform identifier, not a government medical licence.</p><div className="print:hidden"><Button onClick={()=>window.print()}><LocalizedText text="Print / Save as PDF" /></Button></div></section>}
 </DashboardLayout>;
}
