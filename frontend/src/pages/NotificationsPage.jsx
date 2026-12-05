import { notificationDestination } from '../utils/notificationDestination';
import LocalizedText from '../components/LocalizedText';
import React,{useEffect,useState} from 'react';
import {Link} from 'react-router-dom';
import api from '../api/client';
import {apiError} from '../utils/apiError';
import DashboardLayout from '../layouts/DashboardLayout';
import Button from '../components/Button';
import {useAuth} from '../state/AuthContext';
export default function NotificationsPage(){
 const {user}=useAuth();const [page,setPage]=useState(1),[data,setData]=useState(null),[error,setError]=useState(''),[revision,setRevision]=useState(0),[busy,setBusy]=useState(false);
 useEffect(()=>{let active=true;setError('');setData(null);api.get('/notifications/page',{params:{page}}).then(r=>{if(active)setData(r.data);}).catch(e=>{if(active)setError(apiError(e));});return()=>{active=false;};},[page,revision]);
 const read=async id=>{setBusy(true);try{await api.patch(id?`/notifications/${id}/read`:'/notifications/read-all');setRevision(v=>v+1);window.dispatchEvent(new Event('arogya:notifications'));}catch(e){setError(apiError(e));}finally{setBusy(false);}};
 const target=n=>notificationDestination(n.type,user.role);
 return <DashboardLayout role={user.role} title="Notifications" subtitle="Updates about your account and care"><div className="flex flex-wrap justify-between gap-3"><p>{data?.unread??'…'} unread</p><Button disabled={busy||!data?.unread} onClick={()=>read()}><LocalizedText text="Mark all as read" /></Button></div>{error?<div role="alert">{error}<Button onClick={()=>setRevision(v=>v+1)}><LocalizedText text="Retry" /></Button></div>:!data?<p role="status"><LocalizedText text="Loading notifications…" /></p>:<><div className="space-y-3">{data.items.length?data.items.map(n=><article key={n.id} className={`rounded-lg border p-4 ${n.isRead?'bg-white':'border-brand-200 bg-brand-50'}`}><h2 className="font-semibold">{n.title}</h2><p className="my-2">{n.message}</p>{n.createdAt&&<time className="text-sm text-slate-500">{new Date(n.createdAt).toLocaleString()}</time>}<div className="mt-3 flex gap-3"><Link className="text-brand-700 underline" to={target(n)}><LocalizedText text="Open related page" /></Link>{!n.isRead&&<Button disabled={busy} size="sm" variant="secondary" onClick={()=>read(n.id)}><LocalizedText text="Mark as read" /></Button>}</div></article>):<p><LocalizedText text="No notifications yet." /></p>}</div><div className="flex justify-between"><Button disabled={page===1} onClick={()=>setPage(page-1)}><LocalizedText text="Previous" /></Button><span><LocalizedText text="Page" /> {page} of {Math.max(1,data.totalPages)}</span><Button disabled={page>=data.totalPages} onClick={()=>setPage(page+1)}><LocalizedText text="Next" /></Button></div></>}</DashboardLayout>;
}
