import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { LocaleProvider } from '../src/state/LocaleContext';
import PrescriptionCard from '../src/components/PrescriptionCard';
import RecordCard from '../src/components/RecordCard';
import PreVisitSummary from '../src/components/PreVisitSummary';
import { useFeatures } from '../src/state/useFeatures';
import * as ai from '../src/api/ai';

vi.mock('../src/state/useFeatures', () => ({ useFeatures: vi.fn() }));
vi.mock('../src/api/ai', () => ({ explainInMyLanguage: vi.fn(), fetchPreVisitSummary: vi.fn() }));

const wrap = (ui) => render(<LocaleProvider>{ui}</LocaleProvider>);
const prescription = { id: 14, medicines: 'Paracetamol 500mg', dosageInstructions: 'Twice daily', MedicalRecord: { visitDate: '2026-11-05' } };
const record = { id: 21, visitDate: '2026-11-05', diagnosis: 'Viral fever', treatment: 'Rest' };

describe('explain in my language', () => {
  beforeEach(() => { vi.clearAllMocks(); localStorage.clear(); });

  it('keeps the old disabled button and calls nothing while the flag is off', () => {
    useFeatures.mockReturnValue({});
    wrap(<PrescriptionCard prescription={prescription} role="patient" />);
    expect(screen.getByRole('button', { name: 'Explain simply' })).toBeDisabled();
    expect(screen.queryByRole('button', { name: 'Explain in my language' })).not.toBeInTheDocument();
  });

  it('is hidden from doctors even when the flag is on', () => {
    useFeatures.mockReturnValue({ explain: true });
    wrap(<RecordCard record={record} role="doctor" />);
    expect(screen.queryByRole('button', { name: 'Explain in my language' })).not.toBeInTheDocument();
  });

  it('explains a patient prescription in the chosen language on request', async () => {
    useFeatures.mockReturnValue({ explain: true });
    ai.explainInMyLanguage.mockResolvedValue({ explanation: 'Take one tablet in the morning and one at night.' });
    wrap(<PrescriptionCard prescription={prescription} role="patient" />);
    expect(screen.queryByRole('button', { name: 'Explain simply' })).not.toBeInTheDocument();
    expect(ai.explainInMyLanguage).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Explain in my language' }));
    expect(await screen.findByText('Take one tablet in the morning and one at night.')).toBeInTheDocument();
    expect(ai.explainInMyLanguage).toHaveBeenCalledWith({ kind: 'prescription', id: 14, language: 'en' });
  });

  it('shows an error without inventing an explanation', async () => {
    useFeatures.mockReturnValue({ explain: true });
    ai.explainInMyLanguage.mockRejectedValue(new Error('down'));
    wrap(<RecordCard record={record} role="patient" />);
    fireEvent.click(screen.getByRole('button', { name: 'Explain in my language' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('temporarily unavailable');
  });
});

describe('pre-visit summary', () => {
  beforeEach(() => vi.clearAllMocks());

  it('renders nothing while the flag is off', () => {
    useFeatures.mockReturnValue({});
    const { container } = wrap(<PreVisitSummary appointmentId={5} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('loads only when the doctor asks and labels AI output', async () => {
    useFeatures.mockReturnValue({ previsitSummary: true });
    ai.fetchPreVisitSummary.mockResolvedValue({ bullets: ['Hypertension on amlodipine'], sources: [], generatedBy: 'ai' });
    wrap(<PreVisitSummary appointmentId={5} />);
    expect(ai.fetchPreVisitSummary).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Show history summary' }));
    expect(await screen.findByText('Hypertension on amlodipine')).toBeInTheDocument();
    expect(screen.getByText(/Check the records before relying on it/)).toBeInTheDocument();
    expect(ai.fetchPreVisitSummary).toHaveBeenCalledWith(5);
  });

  it('says so when there are no earlier records', async () => {
    useFeatures.mockReturnValue({ previsitSummary: true });
    ai.fetchPreVisitSummary.mockResolvedValue({ bullets: [], sources: [], generatedBy: 'none' });
    wrap(<PreVisitSummary appointmentId={5} />);
    fireEvent.click(screen.getByRole('button', { name: 'Show history summary' }));
    expect(await screen.findByText('No earlier records with you for this patient.')).toBeInTheDocument();
  });
});
