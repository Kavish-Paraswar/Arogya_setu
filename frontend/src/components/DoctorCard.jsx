import LocalizedText from './LocalizedText';
import ProviderIdentification from './ProviderIdentification';
import React from 'react';
import { ShieldCheck, CalendarDays, MapPin } from 'lucide-react';
import Button from './Button';
import Card from './Card';
import ProfileAvatar from './ProfileAvatar';
import { formatCurrency, formatDate, formatShortLocation, formatTimeRange, getDoctorName, getSpecializationName } from '../utils/formatters';

export default function DoctorCard({ doctor, nextSlot, onSchedule, onBook, actionLabel = 'Book Appointment' }) {
  const name = getDoctorName(doctor);
  const verified = doctor?.verificationStatus === 'verified';
  return (
    <Card className="flex h-full flex-col p-4">
      <div className="flex items-start gap-3">
        <ProfileAvatar name={name} role="doctor" size="lg" shape="circle" />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
            <h3 className="font-semibold text-slate-950">{name}</h3>
            {verified && (
              <span className="inline-flex items-center gap-1 text-xs font-semibold text-brand-700">
                <ShieldCheck size={14} aria-hidden="true" /> <LocalizedText text="Verified" />
              </span>
            )}
          </div>
          <p className="mt-0.5 text-sm text-slate-600">{getSpecializationName(doctor)}</p>
          <p className="mt-2 flex flex-wrap gap-x-3 gap-y-1 text-sm">
            <span className="text-slate-600">{doctor.experienceYears || 0} years experience</span>
            <span className="font-semibold text-slate-900">{formatCurrency(doctor.consultationFee || 0)}</span>
          </p>
          <ProviderIdentification doctor={doctor} />
        </div>
      </div>

      <div className="mt-4 flex-1 rounded-md bg-paper-sunken p-3">
        {nextSlot ? (
          <>
            <p className="flex items-center gap-2 text-xs font-semibold uppercase tracking-[0.1em] text-field-700">
              <CalendarDays size={14} aria-hidden="true" /> <LocalizedText text="Next village visit" /> </p>
            <p className="mt-1.5 text-sm font-semibold text-slate-900">{formatDate(nextSlot.availableDate)}</p>
            <p className="text-sm text-slate-700">{formatTimeRange(nextSlot)}</p>
            <p className="mt-1 flex items-center gap-1 text-sm text-slate-600">
              <MapPin size={14} aria-hidden="true" />
              {formatShortLocation(nextSlot)}
            </p>
          </>
        ) : (
          <p className="text-sm text-slate-600">No upcoming village visit has been published yet.</p>
        )}
      </div>

      <div className="mt-4 grid grid-cols-2 gap-2">
        <Button variant="secondary" onClick={onSchedule}> <LocalizedText text="View Schedule" /> </Button>
        <Button onClick={onBook} disabled={!nextSlot}>
          {actionLabel}
        </Button>
      </div>
    </Card>
  );
}
