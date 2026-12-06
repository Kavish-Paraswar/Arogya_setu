import { ShellSkeleton } from './LoadingState';
import { useLocale } from '../state/LocaleContext';
import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../state/AuthContext';

export default function ProtectedRoute({ roles, children }) {
  const { user, isAuthenticated, loading } = useAuth();
  const location = useLocation();
  const { translate } = useLocale();

  if (loading) {
    return <ShellSkeleton label={translate('Preparing your workspace...')} />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (roles && !roles.includes(user.role)) {
    return <Navigate to="/" replace />;
  }

  return children;
}
