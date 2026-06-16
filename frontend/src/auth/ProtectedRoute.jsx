import { Navigate } from "react-router-dom";
import { useAuth, homeForRole } from "./AuthContext.jsx";

export default function ProtectedRoute({ role, children }) {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  if (role && user?.role !== role) {
    return <Navigate to={homeForRole(user?.role)} replace />;
  }
  return children;
}
