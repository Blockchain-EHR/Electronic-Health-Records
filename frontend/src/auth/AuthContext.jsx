import { createContext, useContext, useMemo, useState } from "react";

const AuthContext = createContext(null);

function readStored() {
  try {
    const token = localStorage.getItem("ehr_token");
    const userRaw = localStorage.getItem("ehr_user");
    if (!token || !userRaw) return { token: null, user: null };
    return { token, user: JSON.parse(userRaw) };
  } catch {
    return { token: null, user: null };
  }
}

export function AuthProvider({ children }) {
  const [state, setState] = useState(readStored);

  const value = useMemo(
    () => ({
      token: state.token,
      user: state.user,
      isAuthenticated: !!state.token,
      setAuth: (authResponse) => {
        const user = {
          userId: authResponse.userId,
          fullName: authResponse.fullName,
          email: authResponse.email,
          role: authResponse.role,
        };
        localStorage.setItem("ehr_token", authResponse.token);
        localStorage.setItem("ehr_user", JSON.stringify(user));
        setState({ token: authResponse.token, user });
      },
      logout: () => {
        localStorage.removeItem("ehr_token");
        localStorage.removeItem("ehr_user");
        setState({ token: null, user: null });
      },
    }),
    [state]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside AuthProvider");
  return ctx;
}

export function homeForRole(role) {
  if (role === "DOCTOR") return "/doctor/patients";
  if (role === "PATIENT") return "/patient/records";
  return "/login";
}
