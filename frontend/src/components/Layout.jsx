import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext.jsx";

const patientLinks = [
  { to: "/patient/records", label: "My Records" },
  { to: "/patient/access", label: "Doctor Access" },
  { to: "/patient/audit-logs", label: "Audit Logs" },
];

const doctorLinks = [
  { to: "/doctor/patients", label: "Patients" },
  { to: "/doctor/records/new", label: "Upload Record" },
  { to: "/doctor/audit-logs", label: "Audit Logs" },
];

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const links = user?.role === "DOCTOR" ? doctorLinks : patientLinks;

  function onLogout() {
    logout();
    navigate("/login", { replace: true });
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">⚕ Blockchain EHR</div>
        <nav>
          {links.map((l) => (
            <NavLink
              key={l.to}
              to={l.to}
              className={({ isActive }) => (isActive ? "active" : "")}
            >
              {l.label}
            </NavLink>
          ))}
        </nav>
        <div className="user-box">
          <strong>{user?.fullName}</strong>
          <span>{user?.role}</span>
          <button className="secondary small logout" onClick={onLogout}>
            Logout
          </button>
        </div>
      </aside>
      <main className="main">
        <Outlet />
      </main>
    </div>
  );
}
