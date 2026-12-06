import React, { Suspense, lazy } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import ProtectedRoute from './components/ProtectedRoute';
import { ShellSkeleton } from './components/LoadingState';
import { useAuth } from './state/AuthContext';
const ReceiptsPage = lazy(() => import('./pages/ReceiptsPage'));
const CommunicationPage = lazy(() => import('./pages/CommunicationPage'));
const LandingPage = lazy(() => import('./pages/LandingPage'));
const LoginPage = lazy(() => import('./pages/LoginPage'));
const RegisterPage = lazy(() => import('./pages/RegisterPage'));
const PatientDashboard = lazy(() => import('./pages/PatientDashboard'));
const DoctorDashboard = lazy(() => import('./pages/DoctorDashboard'));
const AdminOverviewPage = lazy(() => import('./pages/admin/AdminOverviewPage'));
const AdminListPage = lazy(() => import('./pages/admin/AdminListPage'));
const AdminDetailPage = lazy(() => import('./pages/admin/AdminDetailPage'));
const AppointmentPage = lazy(() => import('./pages/AppointmentPage'));
const MedicalRecordsPage = lazy(() => import('./pages/MedicalRecordsPage'));
const NotificationsPage = lazy(() => import('./pages/NotificationsPage'));
const DoctorsPage = lazy(() => import('./pages/DoctorsPage'));
const DoctorDetailsPage = lazy(() => import('./pages/DoctorDetailsPage'));
const VillageVisitsPage = lazy(() => import('./pages/VillageVisitsPage'));
const PrescriptionsPage = lazy(() => import('./pages/PrescriptionsPage'));
const AIAssistantPage = lazy(() => import('./pages/AIAssistantPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const NotFound = lazy(() => import('./pages/NotFound'));

export default function App() {
  const { user } = useAuth();

  return (
    <Suspense fallback={<ShellSkeleton label="Loading page…" />}><Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/communications" element={<ProtectedRoute roles={['patient', 'doctor', 'admin']}><CommunicationPage /></ProtectedRoute>} />
      <Route path="/login" element={user ? <Navigate to={`/${user.role}`} /> : <LoginPage />} />
      <Route path="/register" element={user ? <Navigate to={`/${user.role}`} /> : <RegisterPage />} />

      <Route
        path="/patient"
        element={
          <ProtectedRoute roles={['patient']}>
            <PatientDashboard />
          </ProtectedRoute>
        }
      />
      <Route
        path="/doctor"
        element={
          <ProtectedRoute roles={['doctor']}>
            <DoctorDashboard />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin"
        element={
          <ProtectedRoute roles={['admin']}>
            <AdminOverviewPage />
          </ProtectedRoute>
        }
      />

      <Route
        path="/appointments"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <AppointmentPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/doctors"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <DoctorsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/doctors/:id"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <DoctorDetailsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/village-visits"
        element={
          <ProtectedRoute roles={['patient', 'admin']}>
            <VillageVisitsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/doctor/schedule"
        element={
          <ProtectedRoute roles={['doctor']}>
            <VillageVisitsPage mode="doctor" />
          </ProtectedRoute>
        }
      />
      <Route
        path="/doctor/visits"
        element={<Navigate to="/doctor/schedule" replace />}
      />
      <Route
        path="/records"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <MedicalRecordsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/prescriptions"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <PrescriptionsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/notifications"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <NotificationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/ai-assistant"
        element={
          <ProtectedRoute roles={['patient']}>
            <AIAssistantPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/profile"
        element={
          <ProtectedRoute roles={['patient', 'doctor', 'admin']}>
            <ProfilePage />
          </ProtectedRoute>
        }
      />

      {['doctors','patients','appointments','schedules','invoices','audit-logs'].map(kind => <Route key={kind} path={`/admin/${kind}`} element={<ProtectedRoute roles={['admin']}><AdminListPage kind={kind} /></ProtectedRoute>} />)}
      {['doctors','patients','invoices'].map(kind => <Route key={kind} path={`/admin/${kind}/:id`} element={<ProtectedRoute roles={['admin']}><AdminDetailPage kind={kind} /></ProtectedRoute>} />)}
      <Route path="/admin/reports" element={<ProtectedRoute roles={['admin']}><AdminOverviewPage reports /></ProtectedRoute>} />
      <Route path="/receipts" element={<ProtectedRoute roles={['patient']}><ReceiptsPage /></ProtectedRoute>} />
      <Route path="*" element={<NotFound />} />
    </Routes></Suspense>
  );
}
