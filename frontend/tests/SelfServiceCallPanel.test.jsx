import React from 'react';
import { beforeEach, expect, it, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import SelfServiceCallPanel from '../src/components/SelfServiceCallPanel';
import api from '../src/api/client';
vi.mock('../src/api/client', () => ({ default: { get: vi.fn(), post: vi.fn() } }));
vi.mock('../src/components/SectionCard', () => ({ default: ({ title, children }) => <section><h2>{title}</h2>{children}</section> }));
const props = { preferences: { phone: '+919876543210', consent: true, verifiedAt: '2026-12-04', language: 'en' }, callingEnabled: true, mode: 'mock', simulationAllowed: true };
const requested = { jobId: 20, verificationCode: '012345', expiresAt: '2099-12-04T10:10:00Z', mode: 'mock' };
const view = { jobId: 20, attemptId: 30, mode: 'mock', jobState: 'IN_PROGRESS', state: 'VERIFY', step: 0, verified: false, ended: false, prompt: 'Enter the six digit code.' };
beforeEach(() => { vi.clearAllMocks(); api.post.mockResolvedValue({ data: requested }); api.get.mockResolvedValue({ data: view }); });
it('requires consent and never automatically requests a call', () => {
  render(<SelfServiceCallPanel {...props} preferences={{ ...props.preferences, consent: false }} />);
  expect(screen.getByRole('button', { name: 'Call Me' })).toBeDisabled();
  expect(api.post).not.toHaveBeenCalled();
});
it('shows a single-use code and removes it after successful verification', async () => {
  render(<SelfServiceCallPanel {...props} />);
  fireEvent.click(screen.getByRole('button', { name: 'Call Me' }));
  expect(await screen.findByLabelText('Call verification code')).toHaveTextContent('012345');
  const field = await screen.findByLabelText('Enter verification code');
  fireEvent.change(field, { target: { value: '012345' } });
  api.post.mockResolvedValue({ data: { ...view, state: 'MENU', step: 1, verified: true, prompt: 'Press 1 for history.' } });
  fireEvent.click(screen.getByRole('button', { name: 'Verify demo call' }));
  await waitFor(() => expect(api.post).toHaveBeenCalledWith('/voice/self-service/20/keypad', { step: 0, digits: '012345' }));
  expect(await screen.findByText('Call verified.')).toBeInTheDocument();
  expect(screen.queryByLabelText('Call verification code')).not.toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Press 9' })).toBeInTheDocument();
});
it('shows backend rejection without claiming a call started', async () => {
  api.post.mockRejectedValue({ response: { data: { message: 'Outside calling hours' } } });
  render(<SelfServiceCallPanel {...props} />);
  fireEvent.click(screen.getByRole('button', { name: 'Call Me' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('Outside calling hours');
  expect(screen.queryByLabelText('Call verification code')).not.toBeInTheDocument();
});
it('never offers a mock keypad for live calls', async () => {
  api.post.mockResolvedValue({ data: { ...requested, mode: 'twilio' } });
  api.get.mockResolvedValue({ data: { ...view, mode: 'twilio' } });
  render(<SelfServiceCallPanel {...props} mode="twilio" simulationAllowed={false} />);
  fireEvent.click(screen.getByRole('button', { name: 'Call Me' }));
  await screen.findByLabelText('Call verification code');
  expect(screen.queryByText('Demo telephone keypad')).not.toBeInTheDocument();
});
