import { useEffect } from 'react';
import api from './client';

// Free-plan AI services sleep when idle and take about a minute to wake. Opening an AI screen asks the API to
// wake the AI service in the background, so it is likely awake by the time the user submits. The API rate-limits
// these pings across all users (AI_WARMUP_MIN_INTERVAL_SECONDS); this only avoids repeat requests from one tab.
const DEFAULT_INTERVAL_MS = 60000;
const configured = Number(import.meta.env.VITE_AI_WARMUP_INTERVAL_MS);
const INTERVAL_MS = Number.isFinite(configured) && configured >= 0 ? configured : DEFAULT_INTERVAL_MS;

let lastWarmup = -Infinity;

export const warmUpAi = (now = Date.now()) => {
  if (now - lastWarmup < INTERVAL_MS) {
    return false;
  }
  lastWarmup = now;
  // Fire and forget: a failed wake-up must never show an error or block the screen.
  api.post('/ai/warmup').catch(() => {});
  return true;
};

export const resetAiWarmupForTests = () => {
  lastWarmup = -Infinity;
};

export const useAiWarmup = () => {
  useEffect(() => {
    warmUpAi();
  }, []);
};
