import { Link } from "react-router-dom";

export default function NotFoundPage() {
  return (
    <div className="auth-wrap">
      <div className="auth-card" style={{ textAlign: "center" }}>
        <h1>404</h1>
        <p className="sub">Page not found.</p>
        <Link to="/">Go home</Link>
      </div>
    </div>
  );
}
