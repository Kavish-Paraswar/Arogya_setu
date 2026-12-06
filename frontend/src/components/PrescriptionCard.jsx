import LocalizedText from './LocalizedText';
import React from 'react';
import { Clock3, FileText, Pill, Printer, Sparkles } from 'lucide-react';
import Badge from './Badge';
import Button from './Button';
import Card from './Card';
import AiExplain, { canExplain } from './AiExplain';
import { useFeatures } from '../state/useFeatures';
import { formatDate, getDoctorName, getPatientName } from '../utils/formatters';

export const printPrescription = (prescription) => {
  const win = window.open('', '_blank', 'width=720,height=900');
  if (!win) return;
  const escapeHtml = (value) =>
    String(value ?? '')
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&#039;');

  win.document.write(`
    <html>
      <head>
        <title>Arogya Rural Prescription</title>
        <style>
          body { font-family: Arial, sans-serif; color: #14211e; padding: 32px; }
          h1 { margin: 0 0 8px; font-size: 24px; }
          .muted { color: #64748b; }
          .box { border: 1px solid #dbe3df; border-radius: 8px; padding: 16px; margin-top: 16px; }
          .label { font-weight: 700; }
        </style>
      </head>
      <body>
        <h1>Arogya Rural Prescription</h1>
        <p class="muted">Digital prescription document</p>
        <div class="box">
          <p><span class="label">Doctor:</span> ${escapeHtml(getDoctorName(prescription.Doctor))}</p>
          <p><span class="label">Specialization:</span> ${escapeHtml(prescription.Doctor?.Specialization?.name)}</p>
          <p><span class="label">Arogya Rural Provider ID:</span> ${escapeHtml(prescription.Doctor?.internalRegistrationId || 'Not provided')}</p>
          <p><span class="label">Medical Council Registration:</span> ${escapeHtml(prescription.Doctor?.medicalCouncilRegistrationNumber || 'Not provided')}</p>
          <p><span class="label">Patient:</span> ${escapeHtml(getPatientName(prescription.Patient))}</p>
          <p><span class="label">Visit:</span> ${escapeHtml(prescription.MedicalRecord?.visitDate || '')}</p>
        </div>
        <div class="box">
          <p><span class="label">Medicines:</span> ${escapeHtml(prescription.medicines)}</p>
          <p><span class="label">Dosage:</span> ${escapeHtml(prescription.dosageInstructions)}</p>
        </div>
      </body>
    </html>
  `);
  win.document.close();
  win.print();
};

export default function PrescriptionCard({ prescription, role }) {
  const explainEnabled = canExplain(useFeatures(), role);
  return (
    <Card className="flex flex-col p-4 sm:p-5">
      <div className="flex items-start justify-between gap-3">
        <p className="flex items-center gap-2 text-xs font-semibold uppercase tracking-[0.1em] text-slate-500">
          <span className="font-display text-base normal-case tracking-normal text-brand-700" aria-hidden="true">℞</span>
          Prescription #{prescription.id}
        </p>
        <Badge label="Digital" variant="subtle" />
      </div>
      <div className="mt-3 flex gap-3">
        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-brand-50 text-brand-700"><Pill size={18} aria-hidden="true" /></span>
        <div className="min-w-0">
          <p className="text-xs font-semibold text-slate-500"><LocalizedText text="Medicines" /></p>
          <p className="mt-0.5 break-words font-display text-lg font-semibold leading-snug text-slate-950">{prescription.medicines}</p>
        </div>
      </div>
      <div className="mt-3 rounded-md border border-dashed border-line-strong bg-paper-sunken/60 p-3">
        <p className="flex items-center gap-1.5 text-xs font-semibold text-slate-500"><Clock3 size={13} aria-hidden="true" /> <LocalizedText text="Dosage instructions" /></p>
        <p className="mt-1 text-sm leading-6 text-slate-800">{prescription.dosageInstructions}</p>
      </div>
      <p className="mt-3 text-sm text-slate-600">{getDoctorName(prescription.Doctor)} · {getPatientName(prescription.Patient)}</p>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-line pt-3 text-sm text-slate-600">
        <span className="inline-flex items-center gap-1">
          <FileText size={15} aria-hidden="true" />
          Visit {formatDate(prescription.MedicalRecord?.visitDate)}
        </span>
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" size="sm" icon={Printer} onClick={() => printPrescription(prescription)}> <LocalizedText text="Print" /> </Button>
          {!explainEnabled && (
            <Button variant="secondary" size="sm" icon={Sparkles} disabled title="Future AI feature"> <LocalizedText text="Explain simply" /> </Button>
          )}
        </div>
      </div>
      <AiExplain kind="prescription" id={prescription.id} role={role} />
    </Card>
  );
}
