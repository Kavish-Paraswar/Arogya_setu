import { describe, expect, it, vi, beforeEach } from 'vitest';
import { renderHook, waitFor } from '@testing-library/react';
import { useFeatures, resetFeatureCacheForTests } from '../src/state/useFeatures';
import * as api from '../src/api/features';

vi.mock('../src/api/features', () => ({ fetchFeatures: vi.fn() }));

describe('useFeatures', () => {
  beforeEach(() => { vi.clearAllMocks(); resetFeatureCacheForTests(); });

  it('starts with everything off and then uses the server flags', async () => {
    api.fetchFeatures.mockResolvedValue({ explain: true, noShow: false });
    const { result } = renderHook(() => useFeatures());
    expect(result.current).toEqual({});
    await waitFor(() => expect(result.current).toEqual({ explain: true, noShow: false }));
  });

  it('keeps everything off when the request fails', async () => {
    api.fetchFeatures.mockRejectedValue(new Error('offline'));
    const { result } = renderHook(() => useFeatures());
    await waitFor(() => expect(api.fetchFeatures).toHaveBeenCalled());
    expect(result.current).toEqual({});
  });

  it('asks the server once for many components', async () => {
    api.fetchFeatures.mockResolvedValue({ explain: true });
    const first = renderHook(() => useFeatures());
    const second = renderHook(() => useFeatures());
    await waitFor(() => expect(second.result.current).toEqual({ explain: true }));
    expect(first.result.current).toEqual({ explain: true });
    expect(api.fetchFeatures).toHaveBeenCalledTimes(1);
  });
});
