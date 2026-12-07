import React from 'react';
import { describe, expect, it } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import { LocaleProvider } from '../src/state/LocaleContext';
import TrendChart from '../src/components/TrendChart';

const trends = { weeks: ['2026-11-23', '2026-11-30'], booked: [1, 4], completed: [3, 0], cancelled: [0, 1] };

describe('TrendChart', () => {
  it('draws one bar segment per non-zero value and an accessible table', () => {
    const { container } = render(<LocaleProvider><TrendChart trends={trends} /></LocaleProvider>);
    expect(container.querySelectorAll('rect')).toHaveLength(4);
    const table = screen.getByRole('table');
    expect(within(table).getAllByRole('row')).toHaveLength(3);
    expect(within(table).getByText('2026-11-30')).toBeInTheDocument();
  });

  it('renders nothing without trend data', () => {
    const { container } = render(<LocaleProvider><TrendChart trends={undefined} /></LocaleProvider>);
    expect(container).toBeEmptyDOMElement();
  });
});
