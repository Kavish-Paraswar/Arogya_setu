import { notificationDestination } from '../utils/notificationDestination';
import LocalizedText from '../components/LocalizedText';
import { useLocale } from '../state/LocaleContext';
import React,{useEffect,useState} from 'react';
import {Link} from 'react-router-dom';
import api from '../api/client';
import {apiError} from '../utils/apiError';
import DashboardLayout from '../layouts/DashboardLayout';
import Button from '../components/Button';
import EmptyState from '../components/EmptyState';
import { SkeletonList } from '../components/LoadingState';
import { ArrowRight, Bell, CheckCircle2 } from 'lucide-react';
import {useAuth} from '../state/AuthContext';
export default function NotificationsPage(){
  const { translate } = useLocale();
 const {user}=useAuth();const [page,setPage]=useState(1),[data,setData]=useState(null),[error,setError]=useState(''),[revision,setRevision]=useState(0),[busy,setBusy]=useState(false);
 useEffect(()=>{let active=true;setError('');setData(null);api.get('/notifications/page',{params:{page}}).then(r=>{if(active)setData(r.data);}).catch(e=>{if(active)setError(apiError(e));});return()=>{active=false;};},[page,revision]);
 const read=async id=>{setBusy(true);try{await api.patch(id?`/notifications/${id}/read`:'/notifications/read-all');setRevision(v=>v+1);window.dispatchEvent(new Event('arogya:notifications'));}catch(e){setError(apiError(e));}finally{setBusy(false);}};
 const target=n=>notificationDestination(n.type,user.role);
 const groups=groupByDay(data?.items||[]);
 return <DashboardLayout role={user.role} title="Notifications" subtitle="Updates about your account and care">
  <div className="flex flex-wrap items-center justify-between gap-3">
   <p className="text-sm text-slate-600"><span className="font-display text-2xl font-semibold text-slate-950">{data?.unread??'…'}</span> <LocalizedText text="unread" /></p>
   <Button variant="secondary" icon={CheckCircle2} disabled={busy||!data?.unread} onClick={()=>read()}><LocalizedText text="Mark all as read" /></Button>
  </div>
  {error?<div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-danger-600/20 bg-danger-50 p-4 text-sm text-danger-700">{error}<Button variant="secondary" size="sm" onClick={()=>setRevision(v=>v+1)}><LocalizedText text="Retry" /></Button></div>
  :!data?<SkeletonList rows={4} label="Loading notifications…" />
  :<>
   {data.items.length?<div className="space-y-6">{groups.map(([label,items])=><section key={label} aria-label={label}>
    <h2 className="mb-2 text-xs font-semibold uppercase tracking-[0.12em] text-slate-500"><LocalizedText text={label} /></h2>
    <ul className="divide-y divide-line overflow-hidden rounded-lg border border-line bg-white">{items.map(n=><li key={n.id} className={`group relative flex gap-3 p-4 ${n.isRead?'':'bg-brand-50/50'}`}>
     <span className={`mt-2 h-2 w-2 shrink-0 rounded-full ${n.isRead?'bg-transparent':'bg-earth-600'}`} aria-hidden="true" />
     <div className="min-w-0 flex-1">
      <div className="flex flex-wrap items-baseline justify-between gap-x-3">
       <h3 className={`text-sm ${n.isRead?'font-medium text-slate-800':'font-semibold text-slate-950'}`}>{n.title}{!n.isRead&&<span className="sr-only"> ({translate('unread')})</span>}</h3>
       {n.createdAt&&<time dateTime={n.createdAt} className="text-xs text-slate-500">{new Date(n.createdAt).toLocaleString()}</time>}
      </div>
      <p className="mt-1 text-sm leading-6 text-slate-600">{n.message}</p>
      <div className="mt-2 flex flex-wrap items-center gap-3">
       <Link className="inline-flex min-h-[32px] items-center gap-1 text-sm font-semibold text-brand-700 hover:text-brand-900" to={target(n)}><LocalizedText text="Open related page" /> <ArrowRight size={14} aria-hidden="true" /></Link>
       {!n.isRead&&<Button disabled={busy} size="sm" variant="ghost" onClick={()=>read(n.id)}><LocalizedText text="Mark as read" /></Button>}
      </div>
     </div>
    </li>)}</ul>
   </section>)}</div>:<EmptyState icon={Bell} title="No notifications yet" text="Booking updates and new records will show up here." />}
   <nav aria-label={translate('Pagination')} className="flex items-center justify-between gap-3"><Button variant="secondary" size="sm" disabled={page===1} onClick={()=>setPage(page-1)}><LocalizedText text="Previous" /></Button><span className="text-sm text-slate-600"><LocalizedText text="Page" /> {page} of {Math.max(1,data.totalPages)}</span><Button variant="secondary" size="sm" disabled={page>=data.totalPages} onClick={()=>setPage(page+1)}><LocalizedText text="Next" /></Button></nav>
  </>}
 </DashboardLayout>;
}

// Presentation only: Today / Yesterday / Earlier, keeping the server's order inside each group.
function groupByDay(items){
 const start=new Date();start.setHours(0,0,0,0);
 const groups=new Map([['Today',[]],['Yesterday',[]],['Earlier',[]]]);
 items.forEach(n=>{const t=n.createdAt?new Date(n.createdAt).getTime():0;const key=t>=start.getTime()?'Today':t>=start.getTime()-86400000?'Yesterday':'Earlier';groups.get(key).push(n);});
 return [...groups.entries()].filter(([,list])=>list.length);
}
