import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { CheckCircle2, Info, X } from 'lucide-react';
import { useLocale } from '../state/LocaleContext';

const ToastContext = createContext(null);
const DURATION = 4000;

/**
 * Lightweight, dependency-free toasts. Used only *in addition to* inline messages, for successful actions.
 * Toasts are announced politely, pause on hover/focus and close on Escape.
 */
export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const nextId = useRef(1);
  const dismiss = useCallback((id) => setToasts((items) => items.filter((item) => item.id !== id)), []);
  const show = useCallback((message, tone = 'success') => {
    const id = nextId.current++;
    setToasts((items) => [...items.slice(-2), { id, message, tone }]);
    return id;
  }, []);
  const value = useMemo(() => ({ show, dismiss }), [show, dismiss]);
  return (
    <ToastContext.Provider value={value}>
      {children}
      {typeof document !== 'undefined' && createPortal(<ToastViewport toasts={toasts} dismiss={dismiss} />, document.body)}
    </ToastContext.Provider>
  );
}

/** Returns { show, dismiss }. Without a provider (for example in isolated tests) it is a harmless no-op. */
export function useToast() {
  return useContext(ToastContext) || { show: () => null, dismiss: () => {} };
}

function ToastViewport({ toasts, dismiss }) {
  return (
    <div
      aria-live="polite"
      aria-relevant="additions"
      className="pointer-events-none fixed inset-x-0 bottom-20 z-[60] flex flex-col items-center gap-2 px-4 lg:bottom-6 lg:items-end lg:pr-6"
    >
      {toasts.map((toast) => (
        <ToastItem key={toast.id} toast={toast} dismiss={dismiss} />
      ))}
    </div>
  );
}

function ToastItem({ toast, dismiss }) {
  const locale = useLocale();
  const onDismiss = useCallback(() => dismiss(toast.id), [dismiss, toast.id]);
  const [paused, setPaused] = useState(false);
  useEffect(() => {
    if (paused) return undefined;
    const timer = setTimeout(onDismiss, DURATION);
    return () => clearTimeout(timer);
  }, [paused, onDismiss]);
  useEffect(() => {
    const onKey = (event) => { if (event.key === 'Escape') onDismiss(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onDismiss]);
  const Icon = toast.tone === 'info' ? Info : CheckCircle2;
  const text = locale?.translate ? locale.translate(toast.message) : toast.message;
  return (
    <div
      role="status"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onFocus={() => setPaused(true)}
      onBlur={() => setPaused(false)}
      className="pointer-events-auto flex w-full max-w-sm animate-toast-in items-start gap-3 rounded-lg bg-slate-900 px-4 py-3 text-sm text-white shadow-soft"
    >
      <Icon size={18} className={toast.tone === 'info' ? 'mt-0.5 text-sky-300' : 'mt-0.5 text-brand-300'} aria-hidden="true" />
      <p className="flex-1 leading-5">{text}</p>
      <button type="button" onClick={onDismiss} aria-label="Dismiss notification" className="-m-1 rounded p-1 text-slate-300 hover:text-white">
        <X size={16} aria-hidden="true" />
      </button>
    </div>
  );
}
