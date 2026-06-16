import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { getAccessiblePatients } from "../../api/access.js";
import { errorMessage } from "../../api/client.js";
import Loader from "../../components/Loader.jsx";
import ErrorMessage from "../../components/ErrorMessage.jsx";
import EmptyState from "../../components/EmptyState.jsx";

export default function AccessiblePatientsPage() {
  const [patients, setPatients] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let alive = true;
    getAccessiblePatients()
      .then((d) => alive && setPatients(d || []))
      .catch((err) => alive && setError(errorMessage(err, "Failed to load patients")))
      .finally(() => alive && setLoading(false));
    return () => { alive = false; };
  }, []);

  if (loading) return <Loader />;

  return (
    <div className="stack">
      <h1 className="page-title">Accessible Patients</h1>
      <ErrorMessage>{error}</ErrorMessage>
      {patients.length === 0 ? (
        <EmptyState>No patients have granted you access yet.</EmptyState>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Granted at</th>
                <th style={{ width: 160 }}></th>
              </tr>
            </thead>
            <tbody>
              {patients.map((p) => (
                <tr key={p.id}>
                  <td>{p.patientFullName}</td>
                  <td>{p.grantedAt ? new Date(p.grantedAt).toLocaleString() : "-"}</td>
                  <td>
                    <Link
                      className="badge blue"
                      style={{ padding: "6px 12px" }}
                      to={`/doctor/patients/${p.patientId}/records`}
                    >
                      View Records
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
