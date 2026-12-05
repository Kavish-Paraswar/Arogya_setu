import LocalizedText from '../../components/LocalizedText';
import AccountRecoveryDialog from '../../components/AccountRecoveryDialog';
import { apiError } from '../../utils/apiError';
import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { adminAction, adminGet, downloadFile } from '../../api/admin';
import AdminShell from './AdminShell';
import { label, value } from './AdminListPage';
import Button from '../../components/Button';
import Badge from '../../components/Badge';
import ConfirmActionModal from '../../components/ConfirmActionModal';
export default function AdminDetailPage({ kind }) {
  const [recovery,setRecovery]=useState(false);
  const { id } = useParams();
  const [data,setData] = useState(null), [error,setError] = useState(''), [action,setAction] = useState(null);
  useEffect(()=>{ let active=true; setData(null); setError(''); adminGet(`${kind}/${id}`).then(d=>{if(active)setData(d);}).catch(e=>{if(active)setError(apiError(e, 'Unable to load record.'));});return()=>{active=false;}; },[kind,id]);
  const perform = async body => { const d = kind==='invoices' ? await adminAction(`${kind}/${id}/status`,{ paymentStatus:action },'patch') : await adminAction(`${kind}/${id}/${action}`,body); setData(d); };
  const file = async (doc,view) => { try { await downloadFile(`/admin/doctors/${id}/documents/${doc.id}?download=${!view}`,doc.originalFileName,view); } catch { setError('Could not open the document.'); } };
  return <AdminShell title={kind==='invoices'?'Consultation Receipt':'Account Review'}>
    <Link to={`/admin/${kind}`} className="text-brand-700 underline">Back to {kind}</Link>
    {error && <p role="alert" className="text-rose-700">{error}</p>}
    {!data ? !error && <p><LocalizedText text="Loading details…" /></p> : <>
      <section id="admin-receipt" className="rounded-lg border bg-white p-6">
        <h1 className="text-2xl font-semibold">{kind==='invoices'?'Arogya Rural — Consultation Receipt':data.name}</h1>
        <div className="my-3 flex gap-2">{['verificationStatus','accountStatus','paymentStatus'].filter(k=>data[k]).map(k=><Badge key={k} label={data[k]} variant={data[k]} />)}</div>
        {(kind === 'doctors' ? [
          ['Basic Account',['name','email','createdAt','accountStatus']],
          ['Professional Profile',['specialization','qualification','experienceYears','consultationFee']],
          ['Medical Registration',['medicalCouncilName','medicalCouncilRegistrationNumber','registrationState','registrationYear']],
          ['Verification Information',['verificationStatus','verificationSubmittedAt','verifiedAt','verifiedBy','internalRegistrationId','verificationNote','verificationSourceUrl','rejectionReason']],
          ['Platform Activity',['totalSchedules','upcomingSchedules','totalAppointments','bookedAppointments','completedAppointments','cancelledAppointments','totalMedicalRecords']]
        ] : [['Details',Object.keys(data).filter(key=>!['documents','metadata'].includes(key))]]).map(([title,keys])=><section key={title} className="mt-5 border-t pt-4"><h2 className="mb-3 text-lg font-semibold">{title}</h2><dl className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{keys.map(key=><div key={key}><dt className="text-sm text-slate-500">{label(key)}</dt><dd className="break-words font-medium">{value(data[key])}</dd></div>)}</dl></section>)}
        <p className="mt-5 text-sm text-slate-500">Arogya Rural Provider ID is an internal platform identifier and is not a government medical registration number.</p>
      </section>
      {data.documents && <section className="rounded-lg border bg-white p-5"><h2 className="mb-3 text-lg font-semibold"><LocalizedText text="Verification documents" /></h2><p className="mb-3 text-sm text-slate-500">Doctor authenticity is manually reviewed using submitted professional information and documents. No automatic government-registry verification.</p>{data.documents.length ? data.documents.map(doc=><div key={doc.id} className="flex flex-wrap items-center gap-3 border-t py-3"><span className="flex-1">{doc.documentType}: {doc.originalFileName} · {Math.ceil(doc.fileSize/1024)} KB</span><Button variant="secondary" onClick={()=>file(doc,true)}><LocalizedText text="View" /></Button><Button variant="secondary" onClick={()=>file(doc,false)}><LocalizedText text="Download" /></Button></div>):<p><LocalizedText text="No documents uploaded." /></p>}</section>}
      {data.futureBookedAppointments>0 && <div className="rounded border border-amber-200 bg-amber-50 p-4">This doctor has {data.futureBookedAppointments} future booked appointments. <Link className="underline" to={`/admin/appointments?doctorId=${id}&status=booked`}>Review appointments</Link>. Suspension preserves these appointments.</div>}
      <div className="flex flex-wrap gap-3 print:hidden">
        {["doctors","patients"].includes(kind)&&<Button variant="secondary" onClick={()=>setRecovery(true)}><LocalizedText text="Reset account password" /></Button>}
        {kind==='doctors' && data.verificationStatus==='pending' && <><Button onClick={()=>setAction('verify')}><LocalizedText text="Approve Doctor" /></Button><Button variant="danger" onClick={()=>setAction('reject')}><LocalizedText text="Reject Doctor" /></Button></>}
        {kind!=='invoices' && <Button variant={data.accountStatus==='active'?'danger':'primary'} onClick={()=>setAction(data.accountStatus==='active'?'suspend':'reactivate')}>{data.accountStatus==='active'?'Suspend Account':'Reactivate Account'}</Button>}
        {kind==='invoices' && <><Button variant="secondary" onClick={()=>window.print()}><LocalizedText text="Print / Save as PDF" /></Button>{['paid','unpaid','waived'].filter(s=>s!==data.paymentStatus).map(s=><Button key={s} onClick={()=>setAction(s)}>Mark {s}</Button>)}</>}
      </div>
      {recovery&&<AccountRecoveryDialog kind={kind} id={id} onClose={()=>setRecovery(false)}/>}
      {action && <ConfirmActionModal title={label(action)} requireReason={action==='reject'} review={action==='verify'} message={action==='suspend'?`Suspend this account? Existing appointments and history will be retained.${data.futureBookedAppointments ? ` There are ${data.futureBookedAppointments} future booked appointments.` : ''}`:`Confirm ${action} for ${data.name || data.invoiceNumber}?`} onConfirm={perform} onClose={()=>setAction(null)} />}
    </>}
  </AdminShell>;
}
