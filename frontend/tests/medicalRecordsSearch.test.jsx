import React from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { LocaleProvider } from '../src/state/LocaleContext';
import MedicalRecordsPage, { SEARCH_DEBOUNCE_MS } from '../src/pages/MedicalRecordsPage';
import { fetchRecords } from '../src/api/records';

vi.mock('../src/api/records', () => ({ fetchRecords: vi.fn() }));
vi.mock('../src/state/AuthContext', () => ({ useAuth: () => ({ user: { id: 1, role: 'patient', patientId: 12 } }) }));
vi.mock('../src/layouts/DashboardLayout', () => ({ default: ({ children }) => <main>{children}</main> }));
vi.mock('../src/state/useFeatures', () => ({ useFeatures: () => ({}) }));
vi.mock('../src/api/aiWarmup', () => ({ useAiWarmup: () => {} }));

const flush = async () => { await act(async () => {}); };

describe('MedicalRecordsPage search', () => {
  beforeEach(() => { vi.useFakeTimers(); vi.clearAllMocks(); fetchRecords.mockResolvedValue([]); });
  afterEach(() => vi.useRealTimers());

  it('sends one request after typing pauses instead of one per keystroke', async () => {
    render(<LocaleProvider><MedicalRecordsPage /></LocaleProvider>);
    await flush();
    expect(fetchRecords).toHaveBeenCalledTimes(1);
    const box = screen.getAllByRole('textbox')[0];
    for (const value of ['f', 'fe', 'fev', 'fever']) {
      fireEvent.change(box, { target: { value } });
      await act(async () => { vi.advanceTimersByTime(100); });
    }
    expect(fetchRecords).toHaveBeenCalledTimes(1);
    await act(async () => { vi.advanceTimersByTime(SEARCH_DEBOUNCE_MS); });
    await flush();
    expect(fetchRecords).toHaveBeenCalledTimes(2);
    expect(fetchRecords).toHaveBeenLastCalledWith(expect.objectContaining({ q: 'fever', patientId: 12 }));
  });

  it('ignores a slow earlier response that arrives after a newer one', async () => {
    let resolveFirst;
    fetchRecords.mockImplementationOnce(() => new Promise((resolve) => { resolveFirst = resolve; }));
    fetchRecords.mockResolvedValueOnce([{ id: 2, visitDate: '2026-11-05', diagnosis: 'Newer result' }]);
    render(<LocaleProvider><MedicalRecordsPage /></LocaleProvider>);
    fireEvent.change(screen.getAllByRole('textbox')[0], { target: { value: 'new' } });
    await act(async () => { vi.advanceTimersByTime(SEARCH_DEBOUNCE_MS); });
    await flush();
    expect(screen.getByText('Newer result')).toBeInTheDocument();
    await act(async () => { resolveFirst([{ id: 1, visitDate: '2026-10-01', diagnosis: 'Stale result' }]); });
    expect(screen.queryByText('Stale result')).not.toBeInTheDocument();
    expect(screen.getByText('Newer result')).toBeInTheDocument();
  });
});
