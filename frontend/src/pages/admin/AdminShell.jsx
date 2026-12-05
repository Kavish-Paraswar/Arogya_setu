import React from 'react';
import { NavLink } from 'react-router-dom';
import DashboardLayout from '../../layouts/DashboardLayout';
export const sections = [['','Overview'],['doctors?verificationStatus=pending','Doctor Verification'],['doctors','Doctors'],['patients','Patients'],['appointments','Appointments'],['schedules','Village Schedules'],['invoices','Billing'],['reports','Reports'],['audit-logs','Audit Logs']];
export default function AdminShell({ title, children }) {
  return <DashboardLayout role="admin" title={title} subtitle="Arogya Rural Administration Portal"><nav aria-label="Administration" className="flex flex-wrap gap-2">{sections.map(([path,label]) => <NavLink key={label} to={`/admin${path ? '/' + path : ''}`} end className="rounded border bg-white px-3 py-2 text-sm font-medium hover:bg-brand-50">{label}</NavLink>)}</nav>{children}</DashboardLayout>;
}
