import LocalizedText from './LocalizedText';
import React from 'react';
import { ClipboardCheck, FileText, Pill, Printer, Stethoscope, UserRound } from 'lucide-react';
import Button from './Button';
import Card from './Card';
import Badge from './Badge';
import AiExplain from './AiExplain';
import { DateBlock } from './DateBlock';
import { formatDate, getDoctorName, getPatientName } from '../utils/formatters';

const prescriptions = (record) => record.Prescriptions || record.prescriptions || [];

const escapeHtml = (value) =>
  String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;');

const printRecordPrescription = (record) => {
  const items = prescriptions(record);
  const win = window.open('', '_blank', 'width=720,height=900');
  if (!win) return;
  win.document.write(`
    <html>
      <head>
        <title>Arogya Rural Record #${record.id}</title>
        <style>
          body { font-family: Arial, sans-serif; padding: 32px; color: #14211e; }
          h1 { font-size: 24px; margin: 0 0 8px; }
          .muted { color: #64748b; }
          .block { border: 1px solid #dbe3df; border-radius: 8px; padding: 16px; margin-top: 16px; }
          .label { font-weight: 700; }
        </style>
      </head>
      <body>
        <h1>Arogya Rural Medical Record</h1>
        <p class="muted">Visit ${escapeHtml(record.visitDate)}</p>
        <div class="block">
          <div><span class="label">Patient:</span> ${escapeHtml(getPatientName(record.Patient))}</div>
          <div><span class="label">Doctor:</span> ${escapeHtml(getDoctorName(record.Doctor))}</div>
        </div>
        <div class="block"><span class="label">Diagnosis:</span> ${escapeHtml(record.diagnosis)}</div>
        <div class="block"><span class="label">Treatment:</span> ${escapeHtml(record.treatment)}</div>
        <div class="block"><span class="label">Notes:</span> ${escapeHtml(record.notes)}</div>
        ${items
          .map(
            (item) => `
              <div class="block">
                <div><span class="label">Medicines:</span> ${escapeHtml(item.medicines)}</div>
                <div><span class="label">Dosage:</span> ${escapeHtml(item.dosageInstructions)}</div>
              </div>
            `
          )
          .join('')}
      </body>
    </html>
  `);
  win.document.close();
  win.print();
};

export default function RecordCard({ record, role }) {
  const recordPrescriptions = prescriptions(record);
  return (
    <Card className="p-4 sm:p-5">
      <div className="flex gap-4">
        <DateBlock date={record.visitDate} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div className="min-w-0">
              <p className="text-xs font-medium text-slate-500"><LocalizedText text="Diagnosis" /> · <LocalizedText text="Consultation on" /> {formatDate(record.visitDate)}</p>
              <h3 className="mt-0.5 font-display text-lg font-semibold leading-snug text-slate-950">{record.diagnosis || 'Not recorded'}</h3>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {recordPrescriptions.length > 0 && <Badge label={`${recordPrescriptions.length} prescription`} variant="subtle" />}
              {recordPrescriptions.length > 0 && (
                <Button variant="secondary" size="sm" icon={Printer} onClick={() => printRecordPrescription(record)}> <LocalizedText text="Print" /> </Button>
              )}
            </div>
          </div>
          <p className="mt-1.5 flex flex-wrap gap-x-4 gap-y-1 text-sm text-slate-600">
            <span className="inline-flex items-center gap-1.5"><UserRound size={14} aria-hidden="true" />{getPatientName(record.Patient)}</span>
            <span className="inline-flex items-center gap-1.5"><Stethoscope size={14} aria-hidden="true" />{getDoctorName(record.Doctor)}</span>
          </p>

          <dl className="mt-4 text-sm">
            <div className="rounded-md bg-paper-sunken p-3">
              <dt className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-[0.08em] text-slate-500"><ClipboardCheck size={13} aria-hidden="true" /> <LocalizedText text="Treatment" /></dt>
              <dd className="mt-1 leading-6 text-slate-800">{record.treatment || 'Not recorded'}</dd>
            </div>
          </dl>

          {record.notes && (
            <div className="mt-3 border-l-2 border-line-strong pl-3">
              <p className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-[0.08em] text-slate-500">
                <FileText size={13} aria-hidden="true" /> <LocalizedText text="Doctor notes" /> </p>
              <p className="mt-1 text-sm leading-6 text-slate-700">{record.notes}</p>
            </div>
          )}

          {recordPrescriptions.length > 0 && (
            <ul className="mt-3 space-y-2">
              {recordPrescriptions.map((prescription) => (
                <li key={prescription.id} className="flex gap-3 rounded-md border border-brand-100 bg-brand-50/70 p-3 text-sm text-slate-700">
                  <Pill size={16} className="mt-0.5 shrink-0 text-brand-700" aria-hidden="true" />
                  <div className="min-w-0">
                    <p>
                      <span className="font-semibold text-slate-900"><LocalizedText text="Medicines:" /> </span>
                      {prescription.medicines}
                    </p>
                    <p className="mt-1">
                      <span className="font-semibold text-slate-900"><LocalizedText text="Dosage:" /> </span>
                      {prescription.dosageInstructions}
                    </p>
                  </div>
                </li>
              ))}
            </ul>
          )}

          <AiExplain kind="record" id={record.id} role={role} />
        </div>
      </div>
    </Card>
  );
}
