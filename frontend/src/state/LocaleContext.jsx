import { translateText } from '../i18n/messages';
import React, { createContext, useContext, useMemo, useState, useEffect } from 'react';
import { copy, languages } from '../i18n/copy';

const LocaleContext = createContext();

export function LocaleProvider({ children }) {
  const [language, setLanguage] = useState(() => ['en','hi','mr'].includes(localStorage.getItem('arogya-language')) ? localStorage.getItem('arogya-language') : 'en');

  useEffect(() => { document.documentElement.lang = language; }, [language]);

  const updateLanguage = (code) => {
    if (!['en','hi','mr'].includes(code)) return;
    setLanguage(code);
    localStorage.setItem('arogya-language', code);
  };

  const value = useMemo(
    () => ({
      language,
      translate: (text) => translateText(text, language),
      languages,
      setLanguage: updateLanguage,
      t: copy[language] || copy.en
    }),
    [language]
  );

  return <LocaleContext.Provider value={value}>{children}</LocaleContext.Provider>;
}

export function useLocale() {
  return useContext(LocaleContext);
}
