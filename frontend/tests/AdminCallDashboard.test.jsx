import React from 'react';
import { beforeEach, expect, it, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import AdminCallDashboard from '../src/components/AdminCallDashboard';
import { getVoiceDashboard, voiceAction } from '../src/api/voice';
vi.mock('../src/api/voice', () => ({ getVoiceDashboard: vi.fn(), voiceAction: vi.fn() }));
vi.mock('../src/components/SectionCard', () => ({ default: ({ title, action, children }) => <section><h2>{title}</h2>{action}{children}</section> }));
const call = { attemptId: 1, jobId: 3, patientName: 'Asha', phoneLast4: '0768', purpose: 'PATIENT_SELF_SERVICE', language: 'mr', mode: 'twilio', startedAt: '2026-12-05T05:00:00Z', durationSeconds: 75, outcome: 'APPOINTMENT_BOOKED', category: 'COMPLETED' };
const data = { generatedAt: '2026-12-06T05:00:00Z', calling: { enabled: true, mode: 'twilio', dailyLimit: 7, usedToday: 2 },
  kpis: { callsToday: 2, callsWeek: 5, connectedWeek: 4, connectRate: 0.8, completedWeek: 3, failedWeek: 1, bookedWeek: 1, averageDurationSeconds: 75, openCallbacks: 1 },
  daily: Array.from({ length: 7 }, (_, i) => ({ date: new Date(Date.UTC(2026, 10, 30 + i)).toISOString().slice(0, 10), calls: i, connected: 0, completed: 0 })),
  categories: { COMPLETED: 3, NOT_REACHED: 1 }, outcomes: {}, languages: { mr: 5 },
  recentCalls: [call], failures: [{ ...call, attemptId: 2, category: 'NOT_REACHED', transportStatus: 'NO_ANSWER' }],
  openCallbacks: [{ id: 9, patientName: 'Asha', reason: 'PATIENT_REQUEST', status: 'OPEN', requestedAt: '2026-12-05T05:00:00Z' }] };
beforeEach(() => { vi.clearAllMocks(); getVoiceDashboard.mockResolvedValue(data); voiceAction.mockResolvedValue({}); });
it('shows KPIs, labelled results and recent calls', async () => {
  render(<AdminCallDashboard />);
  expect(await screen.findByText('80%')).toBeInTheDocument();
  expect(screen.getByText('1m 15s', { selector: 'p' })).toBeInTheDocument();
  expect(screen.getAllByText('Completed').length).toBeGreaterThan(0);
  expect(screen.getAllByText('Not reached').length).toBeGreaterThan(0);
  expect(screen.getByRole('table')).toHaveTextContent('Asha');
  expect(screen.getByRole('table')).toHaveTextContent('मराठी');
});
it('resolves an open callback with a note', async () => {
  render(<AdminCallDashboard />);
  const note = await screen.findByLabelText('Resolution note for callback 9');
  fireEvent.change(note, { target: { value: 'Called back' } });
  fireEvent.click(screen.getByRole('button', { name: 'Resolve' }));
  await waitFor(() => expect(voiceAction).toHaveBeenCalledWith('callbacks/9/resolve', { value: 'Called back' }));
});
