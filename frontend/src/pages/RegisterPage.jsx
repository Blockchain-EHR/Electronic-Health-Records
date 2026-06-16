import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { registerRequest } from "../api/auth.js";
import { useAuth, homeForRole } from "../auth/AuthContext.jsx";
import { errorMessage } from "../api/client.js";
import ErrorMessage, {
  SuccessMessage,
} from "../components/ErrorMessage.jsx";

const ETHEREUM_ADDRESS_PATTERN = /^0x[0-9a-f]{40}$/;

export default function RegisterPage() {
  const { setAuth } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    fullName: "",
    email: "",
    password: "",
    role: "PATIENT",
    walletAddress: "",
  });

  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [loading, setLoading] = useState(false);

  function update(key) {
    return (event) => {
      setForm((currentForm) => ({
        ...currentForm,
        [key]: event.target.value,
      }));
    };
  }

  async function onSubmit(event) {
    event.preventDefault();

    setError(null);
    setSuccess(null);

    const normalizedWalletAddress = form.walletAddress
        .trim()
        .toLowerCase();

    if (!ETHEREUM_ADDRESS_PATTERN.test(normalizedWalletAddress)) {
      setError(
          "Enter a valid Ethereum wallet address beginning with 0x and containing 40 hexadecimal characters.",
      );
      return;
    }

    setLoading(true);

    try {
      const response = await registerRequest({
        ...form,
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        walletAddress: normalizedWalletAddress,
      });

      setSuccess("Account created. Redirecting...");
      setAuth(response);

      setTimeout(() => {
        navigate(homeForRole(response.role), {
          replace: true,
        });
      }, 400);
    } catch (requestError) {
      setError(
          errorMessage(
              requestError,
              "Registration failed",
          ),
      );
    } finally {
      setLoading(false);
    }
  }

  return (
      <div className="auth-wrap">
        <div className="auth-card">
          <h1>Create account</h1>

          <p className="sub">
            Register as a patient or a doctor.
          </p>

          <ErrorMessage>{error}</ErrorMessage>
          <SuccessMessage>{success}</SuccessMessage>

          <form className="form" onSubmit={onSubmit}>
            <label>
              Full name

              <input
                  type="text"
                  value={form.fullName}
                  onChange={update("fullName")}
                  required
                  maxLength={100}
                  autoComplete="name"
              />
            </label>

            <label>
              Email

              <input
                  type="email"
                  value={form.email}
                  onChange={update("email")}
                  required
                  maxLength={150}
                  autoComplete="email"
              />
            </label>

            <label>
              Password

              <input
                  type="password"
                  value={form.password}
                  onChange={update("password")}
                  required
                  minLength={8}
                  maxLength={100}
                  autoComplete="new-password"
              />
            </label>

            <label>
              Role

              <select
                  value={form.role}
                  onChange={update("role")}
              >
                <option value="PATIENT">
                  Patient
                </option>

                <option value="DOCTOR">
                  Doctor
                </option>
              </select>
            </label>

            <label>
              Blockchain wallet address

              <input
                  type="text"
                  value={form.walletAddress}
                  onChange={update("walletAddress")}
                  placeholder="0x..."
                  required
                  minLength={42}
                  maxLength={42}
                  pattern="0[xX][0-9a-fA-F]{40}"
                  title="Enter 0x followed by 40 hexadecimal characters."
                  autoComplete="off"
                  spellCheck={false}
              />

              <span className="muted">
              Enter only your public wallet address. Never enter a private key.
            </span>
            </label>

            <button
                type="submit"
                disabled={loading}
            >
              {loading
                  ? "Creating..."
                  : "Register"}
            </button>
          </form>

          <p
              className="muted"
              style={{ marginTop: 14 }}
          >
            Already have an account?{" "}
            <Link to="/login">
              Sign in
            </Link>
          </p>
        </div>
      </div>
  );
}