import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { LocaleProvider } from '../src/state/LocaleContext';
import AiSymptomAssistant from '../src/components/AiSymptomAssistant';
import * as ai from '../src/api/ai';

vi.mock('../src/api/ai', () => ({ analyzeSymptoms: vi.fn(), transcribeVoice: vi.fn() }));
vi.mock('../src/state/useFeatures', () => ({ useFeatures: () => ({}) }));
vi.mock('../src/api/aiWarmup', () => ({ useAiWarmup: () => {} }));

const assessment = (urgency) => ({
  assessment: { urgency, recommendedSpecialization: 'General Medicine', reason: 'r', recommendation: 'Go now', warningSigns: [] },
  doctors: []
});
const wrap = () => render(<MemoryRouter><LocaleProvider><AiSymptomAssistant /></LocaleProvider></MemoryRouter>);
const analyze = () => {
  fireEvent.change(screen.getByRole('textbox'), { target: { value: 'severe chest pain since morning' } });
  fireEvent.click(screen.getByRole('button', { name: 'Analyze Symptoms' }));
};

describe('AiSymptomAssistant', () => {
  beforeEach(() => { vi.clearAllMocks(); localStorage.clear(); });

  it('shows a call-108 emergency banner for EMERGENCY results', async () => {
    ai.analyzeSymptoms.mockResolvedValue(assessment('EMERGENCY'));
    wrap();
    analyze();
    const banner = await screen.findByRole('alert');
    expect(banner).toHaveTextContent('This may be an emergency');
    expect(screen.getByRole('link', { name: 'Call 108' })).toHaveAttribute('href', 'tel:108');
    expect(screen.getByText('Emergency')).toBeInTheDocument();
  });

  it('shows no banner for other urgencies and labels urgency in words', async () => {
    ai.analyzeSymptoms.mockResolvedValue(assessment('LOW'));
    wrap();
    analyze();
    expect(await screen.findByText('Low urgency')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Call 108' })).not.toBeInTheDocument();
  });

  it('tells the patient when the answer is a fallback, and stays quiet for model answers', async () => {
    const fallback = assessment('MEDIUM');
    fallback.assessment.source = 'fallback';
    ai.analyzeSymptoms.mockResolvedValue(fallback);
    wrap();
    analyze();
    expect(await screen.findByText('AI assistant is unavailable right now; showing general guidance.')).toBeInTheDocument();
  });

  it('shows no fallback notice for a model answer or an older API without source', async () => {
    ai.analyzeSymptoms.mockResolvedValue(assessment('LOW'));
    wrap();
    analyze();
    await screen.findByText('Low urgency');
    expect(screen.queryByText(/AI assistant is unavailable/)).not.toBeInTheDocument();
  });

  it('localises the fallback notice in Marathi', async () => {
    localStorage.setItem('arogya-language', 'mr');
    const fallback = assessment('MEDIUM');
    fallback.assessment.source = 'fallback';
    ai.analyzeSymptoms.mockResolvedValue(fallback);
    wrap();
    fireEvent.change(screen.getByRole('textbox'), { target: { value: 'ताप आणि खोकला आहे' } });
    fireEvent.submit(screen.getByRole('textbox').closest('form'));
    expect(await screen.findByText('AI सहाय्यक सध्या उपलब्ध नाही; सामान्य मार्गदर्शन दाखवत आहोत.')).toBeInTheDocument();
  });

  it('localises labels in Hindi', async () => {
    localStorage.setItem('arogya-language', 'hi');
    ai.analyzeSymptoms.mockResolvedValue(assessment('EMERGENCY'));
    wrap();
    fireEvent.change(screen.getByRole('textbox'), { target: { value: 'सीने में तेज दर्द' } });
    fireEvent.click(screen.getByRole('button', { name: 'लक्षणों का विश्लेषण करें' }));
    expect(await screen.findByRole('link', { name: '108 पर कॉल करें' })).toHaveAttribute('href', 'tel:108');
    expect(screen.getByText('आपातकाल')).toBeInTheDocument();
  });
});
