import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { registerRequest } from "../api/auth.js";
import { useAuth, homeForRole } from "../auth/AuthContext.jsx";
import { errorMessage } from "../api/client.js";
import ErrorMessage, { SuccessMessage } from "../components/ErrorMessage.jsx";

export default function RegisterPage() {
  const { setAuth } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    fullName: "",
    email: "",
    password: "",
    role: "PATIENT",
  });
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [loading, setLoading] = useState(false);

  function update(key) {
    return (e) => setForm((f) => ({ ...f, [key]: e.target.value }));
  }

  async function onSubmit(e) {
    e.preventDefault();
    setError(null);
    setSuccess(null);
    setLoading(true);
    try {
      const res = await registerRequest(form);
      setSuccess("Account created. Redirecting...");
      setAuth(res);
      setTimeout(() => navigate(homeForRole(res.role), { replace: true }), 400);
    } catch (err) {
      setError(errorMessage(err, "Registration failed"));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-wrap">
      <div className="auth-card">
        <h1>Create account</h1>
        <p className="sub">Register as a patient or a doctor.</p>
        <ErrorMessage>{error}</ErrorMessage>
        <SuccessMessage>{success}</SuccessMessage>
        <form className="form" onSubmit={onSubmit}>
          <label>
            Full name
            <input value={form.fullName} onChange={update("fullName")} required />
          </label>
          <label>
            Email
            <input type="email" value={form.email} onChange={update("email")} required />
          </label>
          <label>
            Password
            <input
              type="password"
              value={form.password}
              onChange={update("password")}
              required
              minLength={8}
            />
          </label>
          <label>
            Role
            <select value={form.role} onChange={update("role")}>
              <option value="PATIENT">Patient</option>
              <option value="DOCTOR">Doctor</option>
            </select>
          </label>
          <button type="submit" disabled={loading}>
            {loading ? "Creating..." : "Register"}
          </button>
        </form>
        <p className="muted" style={{ marginTop: 14 }}>
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </div>
    </div>
  );
}
