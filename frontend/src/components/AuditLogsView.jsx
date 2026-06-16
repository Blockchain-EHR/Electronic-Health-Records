import { useEffect, useState } from "react";
import { getMyAuditLogs } from "../api/audit.js";
import { errorMessage } from "../api/client.js";
import Loader from "./Loader.jsx";
import ErrorMessage from "./ErrorMessage.jsx";
import EmptyState from "./EmptyState.jsx";

function formatDate(value) {
  if (!value) return "-";
  try { return new Date(value).toLocaleString(); } catch { return value; }
}

export default function AuditLogsView({ title }) {
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let alive = true;
    getMyAuditLogs()
      .then((d) => alive && setLogs(d || []))
      .catch((err) => alive && setError(errorMessage(err, "Failed to load audit logs")))
      .finally(() => alive && setLoading(false));
    return () => { alive = false; };
  }, []);

  return (
    <div className="stack">
      <h1 className="page-title">{title}</h1>
      <ErrorMessage>{error}</ErrorMessage>
      {loading ? (
        <Loader />
      ) : logs.length === 0 ? (
        <EmptyState>No audit log entries.</EmptyState>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Action</th>
                <th>User</th>
                <th>Medical Record</th>
                <th>Date</th>
              </tr>
            </thead>
            <tbody>
              {logs.map((l) => (
                <tr key={l.id}>
                  <td><span className="badge blue">{l.action}</span></td>
                  <td>
                    {l.actorFullName}
                    <div className="muted">{l.actorEmail}</div>
                  </td>
                  <td>
                    {l.medicalRecordId ? (
                      <code style={{ fontSize: 11 }}>{l.medicalRecordId}</code>
                    ) : (
                      "-"
                    )}
                  </td>
                  <td>{formatDate(l.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
