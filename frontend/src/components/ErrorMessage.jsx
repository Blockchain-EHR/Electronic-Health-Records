export default function ErrorMessage({ children }) {
  if (!children) return null;
  return <div className="message error">{children}</div>;
}

export function SuccessMessage({ children }) {
  if (!children) return null;
  return <div className="message success">{children}</div>;
}
