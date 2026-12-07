import LocalizedText from '../components/LocalizedText';
import { apiError } from '../utils/apiError';
import React, { useEffect, useRef, useState } from 'react';
import { FileText, Search } from 'lucide-react';
import AiMedicalRecordAssistant from '../components/AiMedicalRecordAssistant';
import EmptyState from '../components/EmptyState';
import PageHeader from '../components/PageHeader';
import RecordCard from '../components/RecordCard';
import SectionCard from '../components/SectionCard';
import DashboardLayout from '../layouts/DashboardLayout';
import { fetchRecords } from '../api/records';
import { useAuth } from '../state/AuthContext';
import { useLocale } from '../state/LocaleContext';
import { SkeletonList } from '../components/LoadingState';
import { useSlashFocus } from '../components/useSlashFocus';

export const SEARCH_DEBOUNCE_MS = 350;

// Presentation only: groups the already-loaded records by visit month, keeping their order.
const groupByMonth = (items, localeTag) => {
  const groups = new Map();
  items.forEach((record) => {
    const value = String(record.visitDate || '').slice(0, 7);
    const [y, m] = value.split('-').map(Number);
    const key = y && m ? new Date(y, m - 1, 1).toLocaleDateString(localeTag, { month: 'long', year: 'numeric' }) : 'Undated';
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(record);
  });
  return [...groups.entries()];
};

export default function MedicalRecordsPage() {
  const { user } = useAuth();
  const [query, setQuery] = useState('');
  const { language } = useLocale();
  const searchRef = useRef(null);
  useSlashFocus(searchRef);
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [date, setDate] = useState('');
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Wait until typing pauses before searching, so each keystroke does not send a request.
  useEffect(() => {
    const timer = setTimeout(() => setDebouncedQuery(query), SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    let active = true;
    const load = async () => {
      setLoading(true);
      setError('');
      try {
        const data = await fetchRecords({
          patientId: user?.role === 'patient' ? user?.patientId : undefined,
          doctorId: user?.role === 'doctor' ? user?.doctorId : undefined,
          date: date || undefined,
          q: debouncedQuery || undefined
        });
        if (active) setRecords(data || []);
      } catch (err) {
        if (!active) return;
        setError(apiError(err, 'We could not load medical records.'));
        setRecords([]);
      } finally {
        if (active) setLoading(false);
      }
    };
    load();
    // Ignore responses from searches that were superseded before they finished.
    return () => { active = false; };
  }, [date, debouncedQuery, user?.id, user?.role, user?.patientId, user?.doctorId]);

  const filtered = records;

  return (
    <DashboardLayout
      role={user?.role || 'patient'}
      title="Medical Records"
      subtitle="Secure consultation history and linked prescriptions"
    >
      <PageHeader
        eyebrow="Medical timeline"
        title={user?.role === 'doctor' ? 'Patient records' : 'Your medical records'}
        text="Consultation records appear after a doctor completes a visit. Prescriptions remain linked to each record."
      />

      <SectionCard title="Search Records" action={<span className="text-sm text-slate-500">{filtered.length} records</span>}>
        <div className="grid gap-3 md:grid-cols-[1fr_220px]">
          <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Keyword" /> <div className="relative mt-1.5">
              <Search className="pointer-events-none absolute left-3 top-3.5 h-4 w-4 text-slate-400" aria-hidden="true" />
              <input
                ref={searchRef}
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Diagnosis, treatment, notes"
                className="field-control h-11 pl-10 pr-10"
                aria-keyshortcuts="/"
              />
              <span className="kbd absolute right-3 top-3 hidden sm:inline-flex" aria-hidden="true">/</span>
            </div>
          </label>
          <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Visit date" /> <input
              type="date"
              value={date}
              onChange={(event) => setDate(event.target.value)}
              className="field-control mt-1.5 h-11"
            />
          </label>
        </div>
      </SectionCard>

      {error && <p role="alert" className="rounded-md border border-danger-600/20 bg-danger-50 px-3 py-2 text-sm font-medium text-danger-700">{error}</p>}

      {user?.role === 'doctor' && <AiMedicalRecordAssistant records={records} loading={loading} />}

      {loading ? (
        <SkeletonList rows={3} label="Loading medical records..." />
      ) : filtered.length > 0 ? (
        <div className="space-y-6">
          {groupByMonth(filtered, { hi: 'hi-IN', mr: 'mr-IN' }[language] || 'en-IN').map(([month, monthRecords]) => (
            <section key={month} aria-label={month}>
              <h2 className="sticky top-[4.25rem] z-10 -mx-1 mb-3 bg-paper/90 px-1 py-1 text-sm font-semibold text-slate-700 backdrop-blur">{month}</h2>
              <div className="relative space-y-3 border-l-2 border-line pl-4 sm:pl-5">
                {monthRecords.map((record) => (
                  <div key={record.id} className="relative">
                    <span className="absolute -left-[1.4rem] top-6 h-2.5 w-2.5 rounded-full bg-brand-600 ring-4 ring-paper sm:-left-[1.65rem]" aria-hidden="true" />
                    <RecordCard record={record} role={user?.role} />
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>
      ) : (
        <EmptyState
          icon={FileText}
          title="No medical records yet"
          text="Your consultation records will appear here after your doctor adds them."
        />
      )}
    </DashboardLayout>
  );
}
