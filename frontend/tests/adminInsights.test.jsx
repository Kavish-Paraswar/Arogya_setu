import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { LocaleProvider } from '../src/state/LocaleContext';
import AdminInsights from '../src/components/AdminInsights';
import { useFeatures } from '../src/state/useFeatures';
import { adminGet } from '../src/api/admin';

vi.mock('../src/state/useFeatures', () => ({ useFeatures: vi.fn() }));
vi.mock('../src/api/admin', () => ({ adminGet: vi.fn() }));

const wrap = (ui) => render(<LocaleProvider>{ui}</LocaleProvider>);

describe('admin insights', () => {
  beforeEach(() => vi.clearAllMocks());

  it('renders and requests nothing while every flag is off', () => {
    useFeatures.mockReturnValue({});
    const { container } = wrap(<AdminInsights />);
    expect(container).toBeEmptyDOMElement();
    expect(adminGet).not.toHaveBeenCalled();
  });

  it('shows only the enabled insight and highlights over-capacity weeks', async () => {
    useFeatures.mockReturnValue({ demandForecast: true });
    adminGet.mockResolvedValue({ note: 'A planning aid.', villages: [{ village: 'Wadi', history: [4, 4, 5], expectedTotal: 9,
      forecast: [{ weekStart: '2026-11-30', expected: 5, slots: 2, overCapacity: true }, { weekStart: '2026-12-07', expected: 4, slots: 6, overCapacity: false }] }] });
    wrap(<AdminInsights />);
    expect(await screen.findByText('Wadi')).toBeInTheDocument();
    expect(adminGet).toHaveBeenCalledTimes(1);
    expect(adminGet).toHaveBeenCalledWith('forecast/villages', { weeks: 4 });
    expect(screen.getByText('5 / 2')).toHaveClass('text-rose-700');
    expect(screen.getByText('4 / 6')).not.toHaveClass('text-rose-700');
    expect(screen.getByRole('img', { name: 'Wadi: weekly appointments' })).toBeInTheDocument();
    expect(screen.queryByText('Symptom check trends')).not.toBeInTheDocument();
  });

  it('lists no-show risk and marks unusual triage weeks', async () => {
    useFeatures.mockReturnValue({ noShow: true, triageTrends: true });
    adminGet.mockImplementation(async (path) => path === 'insights/no-show'
      ? { note: 'Advisory only.', method: 'heuristic', trainedOn: 4, items: [{ appointmentId: 13, date: '2026-12-05', time: '10:00', doctor: 'Dr. Synthetic', village: 'Pimpri', risk: 0.72, level: 'HIGH' }] }
      : { note: 'Anonymous counts.', weeks: [], urgencyTotals: { MEDIUM: 6 }, groups: [{ village: 'Wadi', specialization: 'General Medicine', counts: [1, 1, 6], latest: 6, baselineMean: 1, zScore: 5, alert: true }] });
    wrap(<AdminInsights />);
    expect(await screen.findByText('72% · HIGH')).toBeInTheDocument();
    expect(await screen.findByText('Unusual')).toBeInTheDocument();
    expect(screen.getByText('Advisory only.')).toBeInTheDocument();
  });

  it('shows an error instead of guessing when the AI service is down', async () => {
    useFeatures.mockReturnValue({ noShow: true });
    adminGet.mockRejectedValue(new Error('down'));
    wrap(<AdminInsights />);
    expect(await screen.findByRole('alert')).toHaveTextContent('Unable to load this insight.');
  });
});
