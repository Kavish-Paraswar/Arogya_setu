import LocalizedText from './LocalizedText';
import ProviderIdentification from './ProviderIdentification';
import React from 'react';
import { Link } from 'react-router-dom';
import { CalendarPlus, CheckCircle2, Clock, FileText, MapPin, Trash2, XCircle } from 'lucide-react';
import Badge from './Badge';
import Button from './Button';
import Card from './Card';
import { DateBlock } from './DateBlock';
import ProfileAvatar from './ProfileAvatar';
import { formatDate, formatTime, getDoctorName, getPatientName, getSpecializationName } from '../utils/formatters';

export default function AppointmentCard({
  appointment,
  onCancel,
  onComplete,
  onDelete,
  onReschedule,
  deleting = false,
  updating = false,
  role = 'patient'
}) {
  const doctor = appointment.Doctor || appointment.doctor;
  const patient = appointment.Patient || appointment.patient;
  const primaryName = role === 'doctor' ? getPatientName(patient) : getDoctorName(doctor);
  const secondary = role === 'doctor' ? patient?.village || appointment.reason || 'Patient visit' : getSpecializationName(doctor);

  const accent = { booked: 'bg-brand-500', completed: 'bg-success-600', cancelled: 'bg-slate-300' }[appointment.status] || 'bg-slate-300';

  return (
    <Card className="relative overflow-hidden p-4 pl-5">
      <span aria-hidden="true" className={`absolute inset-y-0 left-0 w-1 ${accent}`} />
      <div className="flex gap-4">
        <DateBlock date={appointment.appointmentDate} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="flex items-center gap-1.5 text-sm font-semibold text-slate-900">
              <Clock size={15} className="text-brand-700" aria-hidden="true" />
              {formatTime(appointment.appointmentTime)}
              <span className="sr-only">, {formatDate(appointment.appointmentDate)}</span>
            </p>
            <Badge label={appointment.status} variant={appointment.status} />
          </div>
          <div className="mt-2 flex min-w-0 items-center gap-2.5">
            <ProfileAvatar name={primaryName} role={role === 'doctor' ? 'patient' : 'doctor'} size="sm" shape="circle" />
            <div className="min-w-0">
              <h3 className="truncate font-semibold text-slate-950">{primaryName}</h3>
              <p className="truncate text-sm text-slate-600">{secondary}</p>
            </div>
          </div>
          <p className="mt-2 flex items-start gap-1.5 text-sm text-slate-600">
            <MapPin size={14} className="mt-1 shrink-0 text-field-700" aria-hidden="true" />
            {appointment.village || 'Consultation location not recorded'}
          </p>
          <ProviderIdentification doctor={doctor} />
        </div>
      </div>

      {appointment.reason && (
        <div className="mt-3 rounded-md bg-paper-sunken p-3 text-sm leading-6 text-slate-700">
          <span className="font-semibold text-slate-900"><LocalizedText text="Reason:" /> </span>
          {appointment.reason}
        </div>
      )}

      {(onReschedule || onCancel || onComplete || onDelete) && (
        <div className="mt-4 flex flex-wrap gap-2 border-t border-line pt-3">
          {onReschedule && appointment.status === 'booked' && (
            <Button variant="secondary" size="sm" icon={CalendarPlus} onClick={() => onReschedule(appointment)} disabled={updating}> <LocalizedText text="Reschedule" /> </Button>
          )}
          {onCancel && appointment.status === 'booked' && (
            <Button variant="secondary" size="sm" icon={XCircle} onClick={() => onCancel(appointment)} disabled={updating}> <LocalizedText text="Cancel" /> </Button>
          )}
          {onComplete && appointment.status === 'booked' && (
            <Button variant="subtle" size="sm" icon={CheckCircle2} onClick={() => onComplete(appointment)} disabled={updating}> <LocalizedText text="Complete Visit" /> </Button>
          )}
          {role === 'doctor' && (
            <Button as={Link} to="/records" variant="secondary" size="sm" icon={FileText}> <LocalizedText text="Patient Records" /> </Button>
          )}
          {onDelete && appointment.status === 'booked' && (
            <Button variant="danger" size="sm" icon={Trash2} onClick={() => onDelete(appointment)} disabled={deleting}> <LocalizedText text="Cancel & Retain" /> </Button>
          )}
        </div>
      )}
    </Card>
  );
}
