import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render } from '@testing-library/react';
import api from '../src/api/client';
import { resetAiWarmupForTests, useAiWarmup, warmUpAi } from '../src/api/aiWarmup';

vi.mock('../src/api/client', () => ({ default: { post: vi.fn() } }));

function Screen() {
  useAiWarmup();
  return <p>AI screen</p>;
}

describe('AI warm-up', () => {
  beforeEach(() => {
    resetAiWarmupForTests();
    api.post.mockReset();
    api.post.mockResolvedValue({ data: { warmup: 'started' } });
  });

  it('asks the API to wake the AI service when an AI screen opens, once per interval', () => {
    render(<Screen />);
    render(<Screen />); // a second AI component on the same page
    expect(api.post).toHaveBeenCalledTimes(1);
    expect(api.post).toHaveBeenCalledWith('/ai/warmup');
  });

  it('pings again after the interval', () => {
    expect(warmUpAi(1_000_000)).toBe(true);
    expect(warmUpAi(1_000_000 + 1000)).toBe(false);
    expect(warmUpAi(1_000_000 + 61_000)).toBe(true);
    expect(api.post).toHaveBeenCalledTimes(2);
  });

  it('never surfaces a failed wake-up', async () => {
    api.post.mockRejectedValue(new Error('network'));
    expect(() => render(<Screen />)).not.toThrow();
    await Promise.resolve();
  });
});
