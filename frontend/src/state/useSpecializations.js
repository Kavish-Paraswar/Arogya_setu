import { useEffect, useState } from 'react';
import { fetchSpecializations } from '../api/specializations';
import { specializations as fallbackSpecializations } from '../data/specializations';

/**
 * Loads specializations from the server. Until the request finishes, or if it fails or returns
 * nothing, the bundled list is used so the pages never render an empty dropdown.
 */
export function useSpecializations() {
  const [items, setItems] = useState(fallbackSpecializations);

  useEffect(() => {
    let active = true;
    fetchSpecializations()
      .then((data) => {
        const valid = Array.isArray(data) ? data.filter((item) => item && item.id != null && item.name) : [];
        if (active && valid.length) setItems(valid);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  return items;
}
