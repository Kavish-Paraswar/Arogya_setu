import React from 'react';
import { Link } from 'react-router-dom';
import { ChevronRight } from 'lucide-react';
import DashboardLayout from '../../layouts/DashboardLayout';
import LocalizedText from '../../components/LocalizedText';

// Kept for reference by other modules; navigation itself now lives in the sidebar and the mobile More sheet.
export const sections = [['','Overview'],['doctors?verificationStatus=pending','Doctor Verification'],['doctors','Doctors'],['patients','Patients'],['appointments','Appointments'],['schedules','Village Schedules'],['invoices','Billing'],['reports','Reports'],['audit-logs','Audit Logs']];

export default function AdminShell({ title, children }) {
  return (
    <DashboardLayout role="admin" title={title} subtitle="Arogya Rural Administration Portal">
      {title !== 'Administration Overview' && (
        <nav aria-label="Breadcrumb">
          <ol className="flex flex-wrap items-center gap-1 text-xs font-medium text-slate-500">
            <li><Link to="/admin" className="hover:text-brand-700"><LocalizedText text="Overview" /></Link></li>
            <li className="flex items-center gap-1">
              <ChevronRight size={12} aria-hidden="true" />
              <span aria-current="page"><LocalizedText text={title} /></span>
            </li>
          </ol>
        </nav>
      )}
      {children}
    </DashboardLayout>
  );
}
