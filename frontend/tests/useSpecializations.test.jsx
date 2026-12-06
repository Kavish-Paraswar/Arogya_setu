import { describe, expect, it, vi, beforeEach } from 'vitest';
import { renderHook, waitFor } from '@testing-library/react';
import { useSpecializations } from '../src/state/useSpecializations';
import { specializations as fallback } from '../src/data/specializations';
import * as api from '../src/api/specializations';

vi.mock('../src/api/specializations', () => ({ fetchSpecializations: vi.fn() }));

describe('useSpecializations', () => {
  beforeEach(() => vi.clearAllMocks());

  it('uses the server list when it loads', async () => {
    api.fetchSpecializations.mockResolvedValue([{ id: 41, name: 'Neonatology' }]);
    const { result } = renderHook(() => useSpecializations());
    expect(result.current).toEqual(fallback);
    await waitFor(() => expect(result.current).toEqual([{ id: 41, name: 'Neonatology' }]));
  });

  it('keeps the bundled list when the request fails', async () => {
    api.fetchSpecializations.mockRejectedValue(new Error('offline'));
    const { result } = renderHook(() => useSpecializations());
    await waitFor(() => expect(api.fetchSpecializations).toHaveBeenCalled());
    expect(result.current).toEqual(fallback);
  });

  it('keeps the bundled list when the server has none', async () => {
    api.fetchSpecializations.mockResolvedValue([]);
    const { result } = renderHook(() => useSpecializations());
    await waitFor(() => expect(api.fetchSpecializations).toHaveBeenCalled());
    expect(result.current).toEqual(fallback);
  });
});
