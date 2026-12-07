import React from 'react';
export default function ProviderIdentification({ doctor }) {
  return <div className="mt-2 space-y-1 text-xs text-slate-600">
    {doctor?.verificationStatus === 'verified' && doctor.internalRegistrationId && <p>Arogya Rural Provider ID: {doctor.internalRegistrationId}</p>}
    {doctor?.medicalCouncilRegistrationNumber && <p>Medical Council Registration: {doctor.medicalCouncilRegistrationNumber}</p>}
  </div>;
}
