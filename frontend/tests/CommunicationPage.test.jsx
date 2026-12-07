import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import CommunicationPage from '../src/pages/CommunicationPage';
import * as api from '../src/api/voice';
const auth = vi.hoisted(() => ({ user: { role: 'patient' } }));
vi.mock('../src/state/AuthContext', () => ({ useAuth: () => auth }));
vi.mock('../src/state/LocaleContext', () => ({ useLocale: () => ({ language: 'en' }) }));
vi.mock('../src/layouts/DashboardLayout', () => ({ default: ({ children }) => <main>{children}</main> }));
vi.mock('../src/components/SectionCard', () => ({ default: ({ title, children }) => <section><h2>{title}</h2>{children}</section> }));
vi.mock('../src/api/voice', () => ({ getVoiceOverview: vi.fn(), getVoicePreferences: vi.fn(), saveVoicePreferences: vi.fn(), voiceAction: vi.fn(), downloadVoiceMetrics: vi.fn() }));
const preference = { phone: '+919876543210', language: 'mr', timezone: 'Asia/Kolkata', windowStart: '09:00', windowEnd: '18:00', consent: true, verifiedAt: '2026-12-01T00:00:00Z', verificationMethod: 'SIMULATED' };
const overview = { jobs: [], followups: [], callbacks: [], mode: 'mock', callingEnabled: true, simulationAllowed: true, totalJobs: 0, pages: 0, metrics: {} };
describe('communication workflow UI', () => {
  it('requires explicit confirmation of the displayed exact proposal', async () => {
    auth.user.role = 'patient';
    api.getVoiceOverview.mockResolvedValue({ ...overview, proposals: [{ proposalId: 'exact-proposal', appointmentId: 7, date: '2027-02-04', time: '12:00', timezone: 'Asia/Kolkata', location: 'Synthetic Clinic', expiresAt: '2027-02-01T10:03:00Z' }] });
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    render(<CommunicationPage />);
    const button = await screen.findByRole('button', { name: 'Confirm appointment change' });
    fireEvent.click(button); expect(api.voiceAction).not.toHaveBeenCalled();
    expect(confirm).toHaveBeenCalledWith(expect.stringContaining('2027-02-04 12:00 (Asia/Kolkata)'));
    confirm.mockReturnValue(true); fireEvent.click(button);
    await waitFor(() => expect(api.voiceAction).toHaveBeenCalledWith('proposals/exact-proposal/confirm', undefined));
    confirm.mockRestore();
  });
  beforeEach(() => { vi.clearAllMocks(); auth.user.role = 'patient'; api.getVoiceOverview.mockResolvedValue(overview); api.getVoicePreferences.mockResolvedValue(preference); api.saveVoicePreferences.mockResolvedValue({}); api.voiceAction.mockResolvedValue({}); });
  it('renders simulated mode and persistent preferences', async () => {
    render(<CommunicationPage />);
    expect(await screen.findByText(/SIMULATED —/)).toBeInTheDocument();
    expect(screen.getByLabelText('Phone with country code')).toHaveValue('+919876543210');
    expect(screen.queryByRole('button', { name: 'Enable calling' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Attest contact verification' })).not.toBeInTheDocument();
  });
  it('requires an admin evidence reference for contact attestation', async () => {
    auth.user.role = 'admin';
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true);
    render(<CommunicationPage />);
    const button = await screen.findByRole('button', { name: 'Attest contact verification' });
    expect(button).toBeDisabled();
    fireEvent.change(screen.getByLabelText('Patient ID'), { target: { value: '12' } });
    fireEvent.change(screen.getByLabelText('Verification or review reference (no medical details)'), { target: { value: 'Synthetic clinic verification ref 123' } });
    fireEvent.click(button);
    await waitFor(() => expect(api.voiceAction).toHaveBeenCalledWith('patients/12/verify', { value: 'Synthetic clinic verification ref 123' }));
    expect(api.saveVoicePreferences).not.toHaveBeenCalled();
    confirm.mockRestore();
  });
  it('changing a phone clears consent and verification in the form', async () => {
    render(<CommunicationPage />); const phone = await screen.findByLabelText('Phone with country code');
    fireEvent.change(phone, { target: { value: '+14155552671' } });
    expect(screen.getByRole('checkbox')).not.toBeChecked();
    expect(screen.getByText(/Contact verification: Not verified/)).toBeInTheDocument();
  });
  it('withdraws consent through the authenticated preference API', async () => {
    render(<CommunicationPage />); fireEvent.click(await screen.findByRole('button', { name: 'Withdraw calling consent' }));
    await waitFor(() => expect(api.saveVoicePreferences).toHaveBeenCalledWith(expect.objectContaining({ consent: false })));
    expect(api.saveVoicePreferences.mock.calls[0][0]).not.toHaveProperty('verifiedAt');
  });
  it('displays API errors instead of claiming success', async () => {
    api.saveVoicePreferences.mockRejectedValue({ response: { data: { message: 'Contact changed; review required' } } });
    render(<CommunicationPage />); fireEvent.click(await screen.findByRole('button', { name: 'Save preferences' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Contact changed; review required');
  });
  it('shows an unresolved callback and sends the doctor resolution', async () => {
    auth.user.role = 'doctor'; api.getVoiceOverview.mockResolvedValue({ ...overview, callbacks: [{ id: 4, reason: 'CALLBACK_REQUESTED', status: 'OPEN' }] });
    render(<CommunicationPage />); fireEvent.change(await screen.findByLabelText('Resolution note'), { target: { value: 'Synthetic callback completed' } });
    fireEvent.click(screen.getByRole('button', { name: 'Resolve request' }));
    await waitFor(() => expect(api.voiceAction).toHaveBeenCalledWith('callbacks/4/resolve', { value: 'Synthetic callback completed' }));
  });
});
