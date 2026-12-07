import React from 'react';
import { useLocale } from '../state/LocaleContext';
export default function LocalizedText({ text }) {
  const { translate } = useLocale();
  return <>{translate(text)}</>;
}
