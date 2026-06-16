import { useCallback, useEffect, useMemo, useState } from "react";
import { getDoctors } from "../../api/users.js";
import {
  getMyGrantedDoctors,
  grantAccess,
  revokeAccess,
} from "../../api/access.js";
import { errorMessage } from "../../api/client.js";
import Loader from "../../components/Loader.jsx";
import ErrorMessage, { SuccessMessage } from "../../components/ErrorMessage.jsx";
import EmptyState from "../../components/EmptyState.jsx";

export default function DoctorAccessPage() {
  const [doctors, setDoctors] = useState([]);
  const [granted, setGranted] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(null);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [d, g] = await Promise.all([getDoctors(), getMyGrantedDoctors()]);
      setDoctors(d || []);
      setGranted(g || []);
    } catch (err) {
      setError(errorMessage(err, "Failed to load doctors"));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const grantedActive = useMemo(
    () => granted.filter((g) => g.active),
    [granted]
  );
  const grantedIds = useMemo(
    () => new Set(grantedActive.map((g) => g.doctorUserId)),
    [grantedActive]
  );
  const availableDoctors = useMemo(
    () => doctors.filter((d) => !grantedIds.has(d.id)),
    [doctors, grantedIds]
  );

  async function onGrant(doctorId) {
    setBusy(doctorId);
    setError(null);
    setSuccess(null);
    try {
      await grantAccess(doctorId);
      setSuccess("Access granted.");
      await load();
    } catch (err) {
      setError(errorMessage(err, "Failed to grant access"));
    } finally {
      setBusy(null);
    }
  }

  async function onRevoke(doctorId) {
    setBusy(doctorId);
    setError(null);
    setSuccess(null);
    try {
      await revokeAccess(doctorId);
      setSuccess("Access revoked.");
      await load();
    } catch (err) {
      setError(errorMessage(err, "Failed to revoke access"));
    } finally {
      setBusy(null);
    }
  }

  if (loading) return <Loader />;

  return (
    <div className="stack">
      <h1 className="page-title">Doctor Access</h1>
      <ErrorMessage>{error}</ErrorMessage>
      <SuccessMessage>{success}</SuccessMessage>

      <section className="stack">
        <h2>Doctors with access</h2>
        {grantedActive.length === 0 ? (
          <EmptyState>No doctors currently have access.</EmptyState>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Name</th><th>Granted at</th><th style={{ width: 140 }}></th></tr>
              </thead>
              <tbody>
                {grantedActive.map((g) => (
                  <tr key={g.id}>
                    <td>{g.doctorFullName}</td>
                    <td>{g.grantedAt ? new Date(g.grantedAt).toLocaleString() : "-"}</td>
                    <td>
                      <button
                        className="danger small"
                        disabled={busy === g.doctorUserId}
                        onClick={() => onRevoke(g.doctorUserId)}
                      >
                        Revoke
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="stack">
        <h2>Available doctors</h2>
        {availableDoctors.length === 0 ? (
          <EmptyState>No additional doctors available.</EmptyState>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Name</th><th>Email</th><th style={{ width: 140 }}></th></tr>
              </thead>
              <tbody>
                {availableDoctors.map((d) => (
                  <tr key={d.id}>
                    <td>{d.fullName}</td>
                    <td>{d.email}</td>
                    <td>
                      <button
                        className="small"
                        disabled={busy === d.id}
                        onClick={() => onGrant(d.id)}
                      >
                        Grant Access
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
