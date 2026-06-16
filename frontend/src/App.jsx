import { Navigate, Route, Routes } from "react-router-dom";
import { useAuth, homeForRole } from "./auth/AuthContext.jsx";
import ProtectedRoute from "./auth/ProtectedRoute.jsx";
import Layout from "./components/Layout.jsx";

import LoginPage from "./pages/LoginPage.jsx";
import RegisterPage from "./pages/RegisterPage.jsx";
import NotFoundPage from "./pages/NotFoundPage.jsx";

import MyRecordsPage from "./pages/patient/MyRecordsPage.jsx";
import DoctorAccessPage from "./pages/patient/DoctorAccessPage.jsx";
import PatientAuditLogsPage from "./pages/patient/AuditLogsPage.jsx";

import AccessiblePatientsPage from "./pages/doctor/AccessiblePatientsPage.jsx";
import PatientRecordsPage from "./pages/doctor/PatientRecordsPage.jsx";
import UploadRecordPage from "./pages/doctor/UploadRecordPage.jsx";
import DoctorAuditLogsPage from "./pages/doctor/AuditLogsPage.jsx";

function RootRedirect() {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  return <Navigate to={homeForRole(user?.role)} replace />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<RootRedirect />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      <Route
        element={
          <ProtectedRoute role="PATIENT">
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="/patient/records" element={<MyRecordsPage />} />
        <Route path="/patient/access" element={<DoctorAccessPage />} />
        <Route path="/patient/audit-logs" element={<PatientAuditLogsPage />} />
      </Route>

      <Route
        element={
          <ProtectedRoute role="DOCTOR">
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="/doctor/patients" element={<AccessiblePatientsPage />} />
        <Route
          path="/doctor/patients/:patientId/records"
          element={<PatientRecordsPage />}
        />
        <Route path="/doctor/records/new" element={<UploadRecordPage />} />
        <Route path="/doctor/audit-logs" element={<DoctorAuditLogsPage />} />
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
