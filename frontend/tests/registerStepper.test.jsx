import React from 'react';
import { afterEach, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { LocaleProvider } from '../src/state/LocaleContext';
import RegisterPage from '../src/pages/RegisterPage';

vi.mock('../src/state/AuthContext', () => ({ useAuth: () => ({ register: vi.fn() }) }));
vi.mock('../src/state/useSpecializations', () => ({ useSpecializations: () => [{ id: 1, name: 'General Medicine' }] }));
vi.mock('../src/api/locations', () => ({
  fetchStates: vi.fn().mockResolvedValue([]),
  fetchDistricts: vi.fn().mockResolvedValue([]),
  fetchTalukas: vi.fn().mockResolvedValue([]),
  fetchVillages: vi.fn().mockResolvedValue([])
}));

afterEach(() => vi.restoreAllMocks());

const renderPage = () => render(<MemoryRouter><LocaleProvider><RegisterPage /></LocaleProvider></MemoryRouter>);

it('renders the stepper without duplicate-key warnings and marks the current step', () => {
  const errors = vi.spyOn(console, 'error').mockImplementation(() => {});
  renderPage();
  const steps = screen.getByRole('list', { name: 'Registration steps' }).querySelectorAll('li');
  expect(steps).toHaveLength(4);
  expect(steps[0]).toHaveAttribute('aria-current', 'step');
  expect(steps[0]).toHaveTextContent('Account');
  expect(steps[1]).not.toHaveAttribute('aria-current');
  expect(errors.mock.calls.some((call) => String(call[0]).includes('same key'))).toBe(false);
});

it('chooses the role with native radio inputs and relabels the second step for doctors', () => {
  renderPage();
  const patient = screen.getByRole('radio', { name: /Patient/ });
  const doctor = screen.getByRole('radio', { name: /Doctor/ });
  expect(patient).toBeChecked();
  fireEvent.click(doctor);
  expect(doctor).toBeChecked();
  expect(screen.getByRole('list', { name: 'Registration steps' })).toHaveTextContent('Professional Details');
});
