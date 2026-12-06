import { useEffect, useState } from 'react';
import { fetchFeatures } from '../api/features';

let cached = null;
let pending = null;

/** Opt-in feature flags from the backend. Everything is off until the request succeeds. */
export function useFeatures() {
  const [features, setFeatures] = useState(cached || {});

  useEffect(() => {
    if (cached) return undefined;
    let active = true;
    pending = pending || fetchFeatures().then((data) => {
      cached = data && typeof data === 'object' ? data : {};
      return cached;
    }).catch(() => {
      pending = null;
      return {};
    });
    pending.then((data) => { if (active) setFeatures(data); });
    return () => { active = false; };
  }, []);

  return features;
}

export function resetFeatureCacheForTests() {
  cached = null;
  pending = null;
}
