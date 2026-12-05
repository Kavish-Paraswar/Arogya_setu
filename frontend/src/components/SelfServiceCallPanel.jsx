import React, { useEffect, useState } from 'react';
import SectionCard from './SectionCard';
import api from '../api/client';

const button = 'rounded-lg border border-brand-200 px-4 py-2 font-semibold text-brand-800 disabled:opacity-50';

export default function SelfServiceCallPanel({ preferences, callingEnabled, mode, simulationAllowed, onChanged }) {
  const [request, setRequest] = useState(null);
  const [call, setCall] = useState(null);
  const [digits, setDigits] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const ready = preferences?.consent && preferences?.verifiedAt && preferences?.language === 'en' && callingEnabled;
  const active = request && !call?.ended;

  useEffect(() => {
    if (!request || call?.ended) return undefined;
    let alive = true;
    const refresh = async () => {
      try {
        const { data } = await api.get(`/voice/self-service/${request.jobId}`);
        if (alive) {
          setCall(data);
          if (data.verified || data.ended) setRequest(previous => previous ? { ...previous, verificationCode: null } : previous);
        }
      } catch (e) { if (alive) setError(e.response?.data?.message || 'Unable to refresh call status.'); }
    };
    refresh();
    const timer = setInterval(refresh, 3000);
    return () => { alive = false; clearInterval(timer); };
  }, [request?.jobId, call?.ended]);

  async function start() {
    setBusy(true); setError(''); setCall(null); setDigits('');
    try {
      const { data } = await api.post('/voice/self-service');
      setRequest(data);
      await onChanged?.();
    } catch (e) { setError(e.response?.data?.message || 'Unable to request a call.'); }
    finally { setBusy(false); }
  }

  async function send(value) {
    setBusy(true); setError('');
    try {
      const { data } = await api.post(`/voice/self-service/${request.jobId}/keypad`, { step: call.step, digits: value });
      setCall(data); setDigits('');
      if (data.verified || data.ended) setRequest(previous => ({ ...previous, verificationCode: null }));
      if (data.ended || data.appointmentId) await onChanged?.();
    } catch (e) { setError(e.response?.data?.message || 'Unable to process keypad input.'); }
    finally { setBusy(false); }
  }

  async function cancel() {
    setBusy(true); setError('');
    try {
      await api.post(`/voice/jobs/${request.jobId}/cancel`);
      setCall(previous => ({ ...previous, ended: true, jobState: 'CANCELLED', prompt: '' }));
      setRequest(previous => ({ ...previous, verificationCode: null }));
      await onChanged?.();
    } catch (e) { setError(e.response?.data?.message || 'Unable to cancel this call.'); }
    finally { setBusy(false); }
  }

  return <SectionCard title="Call Agent">
    <div className="space-y-4">
      <p>Use your phone keypad to hear medical history, book a village appointment, check doctor visits, or request a staff callback.</p>
      <p className="text-sm text-slate-600">English calls are available in this first version. Your saved calling hours and consent apply.</p>
      <p className="text-sm">{mode === 'mock' ? 'Demo mode: no telephone call will be placed.' : 'A call will be placed to your saved, verified number.'} {preferences?.phone && <>Number ending in {preferences.phone.slice(-4)}.</>}</p>
      {!ready && <p className="rounded bg-amber-50 p-3 text-sm text-amber-900">Calling must be enabled. Save your phone number, select English, give consent, and complete contact verification in Communication Preferences.</p>}
      {error && <p role="alert" className="text-red-700">{error}</p>}
      <button className={button} disabled={!ready || busy || !!active} onClick={start}>{busy ? 'Please wait…' : 'Call Me'}</button>
      {request && <div className="space-y-3 rounded-lg border border-slate-200 p-4">
        <p role="status">Call #{request.jobId}: {call?.jobState || 'PENDING'}{call?.ended ? ' — session ended' : ''}</p>
        {request.verificationCode && !call?.ended && <div>
          <p>When the call asks, enter this six-digit code on your phone:</p>
          <p aria-label="Call verification code" className="my-2 text-3xl font-bold tracking-widest">{request.verificationCode}</p>
          <p className="text-sm">Expires at {new Date(request.expiresAt).toLocaleTimeString()}. Keep this page open; the code is not saved in your browser.</p>
        </div>}
        {call?.verified && !call.ended && <p className="font-medium text-green-700">Call verified.</p>}
        {call?.appointmentId && <p className="text-green-700">Appointment #{call.appointmentId} booked. View it on your Appointments page.</p>}
        {simulationAllowed && call?.mode === 'mock' && call.attemptId && !call.ended && <div className="space-y-3 border-t pt-3">
          <p className="font-semibold">Demo telephone keypad</p>
          <p aria-label="Current call prompt" className="rounded bg-slate-50 p-3">{call.prompt}</p>
          {call.state === 'VERIFY' ? <form onSubmit={e => { e.preventDefault(); send(digits); }} className="flex flex-wrap gap-3">
            <label className="text-sm">Verification code<input aria-label="Enter verification code" autoComplete="off" inputMode="numeric" maxLength={6} value={digits} onChange={e => setDigits(e.target.value.replace(/\D/g, ''))} className="ml-2 rounded border p-2" /></label>
            <button className={button} disabled={busy || digits.length !== 6}>Verify demo call</button>
          </form> : <div className="grid max-w-xs grid-cols-3 gap-2">{['1','2','3','4','5','6','7','8','9','0'].map(digit => <button className={button} aria-label={`Press ${digit}`} key={digit} disabled={busy} onClick={() => send(digit)}>{digit}</button>)}</div>}
        </div>}
        {active && <button className={button} disabled={busy} onClick={cancel}>Cancel this call</button>}
      </div>}
    </div>
  </SectionCard>;
}
