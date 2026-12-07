import React, { useId } from 'react';
import clsx from 'clsx';
import LocalizedText from './LocalizedText';

/**
 * Label + control + hint + error, wired with aria-describedby and aria-invalid.
 * Native props (name, value, onChange, required, min, max, type, ...) pass straight through to the control.
 */
export function Field({ label, hint, error, required, className, children, id: givenId }) {
  const autoId = useId();
  const id = givenId || `field-${autoId}`;
  const hintId = hint ? `${id}-hint` : undefined;
  const errorId = error ? `${id}-error` : undefined;
  const describedBy = [hintId, errorId].filter(Boolean).join(' ') || undefined;
  const control = typeof children === 'function' ? children({ id, describedBy, invalid: Boolean(error) }) : children;
  return (
    <div className={clsx('block text-sm', className)}>
      {label && (
        <label htmlFor={id} className="mb-1.5 block font-medium text-slate-700">
          {typeof label === 'string' ? <LocalizedText text={label} /> : label}
          {required && <span className="ml-0.5 text-danger-600" aria-hidden="true">*</span>}
        </label>
      )}
      {control}
      {hint && !error && <p id={hintId} className="mt-1.5 text-xs text-slate-500">{typeof hint === 'string' ? <LocalizedText text={hint} /> : hint}</p>}
      {error && <p id={errorId} className="mt-1.5 text-xs font-medium text-danger-700">{error}</p>}
    </div>
  );
}

const controlClass = (invalid, extra) => clsx('field-control', invalid && 'border-danger-600 focus:border-danger-600', extra);

export function TextInput({ label, hint, error, className, inputClassName, id, ...props }) {
  return (
    <Field label={label} hint={hint} error={error} required={props.required} className={className} id={id}>
      {({ id: controlId, describedBy, invalid }) => (
        <input id={controlId} aria-describedby={describedBy} aria-invalid={invalid || undefined} className={controlClass(invalid, clsx('h-11', inputClassName))} {...props} />
      )}
    </Field>
  );
}

export function Select({ label, hint, error, className, inputClassName, id, children, ...props }) {
  return (
    <Field label={label} hint={hint} error={error} required={props.required} className={className} id={id}>
      {({ id: controlId, describedBy, invalid }) => (
        <select id={controlId} aria-describedby={describedBy} aria-invalid={invalid || undefined} className={controlClass(invalid, clsx('h-11 pr-8', inputClassName))} {...props}>
          {children}
        </select>
      )}
    </Field>
  );
}

export function Textarea({ label, hint, error, className, inputClassName, id, rows = 3, ...props }) {
  return (
    <Field label={label} hint={hint} error={error} required={props.required} className={className} id={id}>
      {({ id: controlId, describedBy, invalid }) => (
        <textarea id={controlId} rows={rows} aria-describedby={describedBy} aria-invalid={invalid || undefined} className={controlClass(invalid, clsx('py-2.5 leading-6', inputClassName))} {...props} />
      )}
    </Field>
  );
}
