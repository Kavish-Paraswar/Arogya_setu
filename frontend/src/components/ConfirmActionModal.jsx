import LocalizedText from './LocalizedText';
import { apiError } from '../utils/apiError';
import React, { useEffect, useRef, useState } from 'react';
import Button from './Button';
export default function ConfirmActionModal({ title, message, requireReason = false, review = false, onConfirm, onClose }) {
  const dialog = useRef(null);
  const [reason, setReason] = useState('');
  const [note, setNote] = useState('');
  const [source, setSource] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => { const previous=document.activeElement; dialog.current.showModal(); return()=>{if(previous instanceof HTMLElement) previous.focus();}; }, []);
  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setError('');
    try { await onConfirm({ reason, verificationNote: note, verificationSourceUrl: source }); onClose(); }
    catch (e) { setError(apiError(e, 'Action failed. Please retry.')); }
    finally { setBusy(false); }
  };
  return <dialog ref={dialog} onCancel={(e) => { e.preventDefault(); if (!busy) onClose(); }} className="w-full max-w-lg rounded-xl p-6 backdrop:bg-slate-950/50" aria-labelledby="action-title">
    <form onSubmit={submit} className="space-y-4">
      <h2 id="action-title" className="text-xl font-semibold">{title}</h2><p>{message}</p>
      <label className="block"><LocalizedText text="Reason" /> {requireReason ? '(required)' : '(optional)'}<textarea autoFocus required={requireReason} maxLength={2000} className="mt-1 w-full rounded border p-2" value={reason} onChange={e => setReason(e.target.value)} /></label>
      {review && <><label className="block"><LocalizedText text="Manual review note" /><textarea maxLength={2000} className="w-full rounded border p-2" value={note} onChange={e => setNote(e.target.value)} /></label><label className="block"><LocalizedText text="Official reference URL (optional)" /><input type="url" maxLength={255} className="w-full rounded border p-2" value={source} onChange={e => setSource(e.target.value)} /></label><p className="text-sm text-slate-500">Approval records your manual review; no automatic government registry check is performed.</p></>}
      {error && <p role="alert" className="text-rose-700">{error}</p>}
      <div className="flex justify-end gap-2"><Button variant="secondary" disabled={busy} onClick={onClose}><LocalizedText text="Cancel" /></Button><Button type="submit" disabled={busy || (requireReason && !reason.trim())}>{busy ? 'Saving…' : 'Confirm'}</Button></div>
    </form>
  </dialog>;
}
