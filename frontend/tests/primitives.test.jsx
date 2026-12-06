import React, { useState } from 'react';
import { expect, it, vi } from 'vitest';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { LocaleProvider } from '../src/state/LocaleContext';
import Button from '../src/components/Button';
import { TextInput } from '../src/components/Field';
import Tabs from '../src/components/Tabs';
import Sheet from '../src/components/Sheet';
import { ToastProvider, useToast } from '../src/components/Toast';

const wrap = (ui) => render(<LocaleProvider>{ui}</LocaleProvider>);

it('Button shows a busy, disabled state while loading', () => {
  const onClick = vi.fn();
  wrap(<Button loading onClick={onClick}>Save</Button>);
  const button = screen.getByRole('button', { name: /save/i });
  expect(button).toBeDisabled();
  expect(button).toHaveAttribute('aria-busy', 'true');
  fireEvent.click(button);
  expect(onClick).not.toHaveBeenCalled();
});

it('TextInput wires label, hint and error to the control', () => {
  const { rerender } = wrap(<TextInput label="Phone" hint="10 digits" name="phone" defaultValue="" />);
  const input = screen.getByLabelText('Phone');
  expect(input).toHaveAttribute('name', 'phone');
  expect(input).toHaveAccessibleDescription('10 digits');
  rerender(<LocaleProvider><TextInput label="Phone" error="Enter a valid number" name="phone" defaultValue="" /></LocaleProvider>);
  expect(screen.getByLabelText('Phone')).toHaveAttribute('aria-invalid', 'true');
  expect(screen.getByLabelText('Phone')).toHaveAccessibleDescription('Enter a valid number');
});

it('Tabs move selection with arrow keys, Home and End', () => {
  function Demo() {
    const [value, setValue] = useState('a');
    return <Tabs label="Views" value={value} onChange={setValue} tabs={[{ value: 'a', label: 'One' }, { value: 'b', label: 'Two' }, { value: 'c', label: 'Three' }]} />;
  }
  wrap(<Demo />);
  const one = screen.getByRole('tab', { name: 'One' });
  expect(one).toHaveAttribute('aria-selected', 'true');
  fireEvent.keyDown(one, { key: 'ArrowRight' });
  expect(screen.getByRole('tab', { name: 'Two' })).toHaveAttribute('aria-selected', 'true');
  expect(screen.getByRole('tab', { name: 'Two' })).toHaveFocus();
  fireEvent.keyDown(screen.getByRole('tab', { name: 'Two' }), { key: 'End' });
  expect(screen.getByRole('tab', { name: 'Three' })).toHaveAttribute('aria-selected', 'true');
  fireEvent.keyDown(screen.getByRole('tab', { name: 'Three' }), { key: 'ArrowRight' });
  expect(screen.getByRole('tab', { name: 'One' })).toHaveAttribute('aria-selected', 'true');
});

it('Sheet returns focus to its opener when closed', () => {
  function Demo() {
    const [open, setOpen] = useState(false);
    return (
      <>
        <button type="button" onClick={() => setOpen(true)}>Open menu</button>
        <Sheet open={open} onClose={() => setOpen(false)} title="Menu"><p>Inside</p></Sheet>
      </>
    );
  }
  wrap(<Demo />);
  const opener = screen.getByRole('button', { name: 'Open menu' });
  opener.focus();
  fireEvent.click(opener);
  expect(screen.getByText('Inside')).toBeInTheDocument();
  fireEvent.click(screen.getByRole('button', { name: 'Close', hidden: true }));
  expect(screen.queryByText('Inside')).not.toBeInTheDocument();
  expect(opener).toHaveFocus();
});

it('Toast announces a message and dismisses itself; useToast is a no-op without a provider', () => {
  vi.useFakeTimers();
  function Trigger() {
    const toast = useToast();
    return <button type="button" onClick={() => toast.show('Appointment booked')}>Book</button>;
  }
  wrap(<ToastProvider><Trigger /></ToastProvider>);
  fireEvent.click(screen.getByRole('button', { name: 'Book' }));
  expect(screen.getByRole('status')).toHaveTextContent('Appointment booked');
  act(() => { vi.advanceTimersByTime(4100); });
  expect(screen.queryByText('Appointment booked')).not.toBeInTheDocument();
  vi.useRealTimers();
  // Without a provider nothing throws.
  render(<LocaleProvider><Trigger /></LocaleProvider>);
  fireEvent.click(screen.getAllByRole('button', { name: 'Book' }).at(-1));
});
