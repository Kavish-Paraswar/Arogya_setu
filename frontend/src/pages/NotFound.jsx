import LocalizedText from '../components/LocalizedText';
import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import Button from '../components/Button';
import Brand from '../components/Brand';
import { RouteMotif } from '../components/Motifs';
import { useAuth } from '../state/AuthContext';

const homes = { patient: ['/patient', 'Go to your dashboard'], doctor: ['/doctor', 'Go to your dashboard'], admin: ['/admin', 'Go to the overview'] };

export default function NotFound() {
  const { user } = useAuth() || {};
  const { pathname } = useLocation();
  const [to, text] = homes[user?.role] || ['/', 'Go home'];
  return (
    <div className="flex min-h-screen flex-col bg-paper px-4 py-6">
      <header className="mx-auto w-full max-w-5xl">
        <Link to="/" className="inline-flex rounded-md" aria-label="Arogya Rural">
          <Brand />
        </Link>
      </header>
      <main className="mx-auto flex w-full max-w-lg flex-1 flex-col items-center justify-center py-12 text-center page-enter">
        <RouteMotif className="h-20 w-64 text-brand-600" />
        <p className="mt-6 eyebrow">404</p>
        <h1 className="mt-2 font-display text-3xl font-semibold text-slate-950 sm:text-4xl"><LocalizedText text="Page not found" /></h1>
        <p className="mt-3 text-sm leading-6 text-slate-600">
          <LocalizedText text="This road doesn't lead anywhere yet. The link may be old, or the page may have moved." />
        </p>
        <p className="mt-3 max-w-full truncate rounded-md bg-paper-sunken px-3 py-1.5 font-mono text-xs text-slate-600">{pathname}</p>
        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <Button as={Link} to={to}><LocalizedText text={text} /></Button>
          <Button variant="secondary" icon={ArrowLeft} onClick={() => window.history.back()}><LocalizedText text="Go back" /></Button>
        </div>
      </main>
    </div>
  );
}
