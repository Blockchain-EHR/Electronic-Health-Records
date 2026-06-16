import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { getPatientRecords } from "../../api/records.js";
import { errorMessage } from "../../api/client.js";
import RecordTable from "../../components/RecordTable.jsx";
import Loader from "../../components/Loader.jsx";
import ErrorMessage from "../../components/ErrorMessage.jsx";
import EmptyState from "../../components/EmptyState.jsx";

export default function PatientRecordsPage() {
  const { patientId } = useParams();
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [forbidden, setForbidden] = useState(false);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    getPatientRecords(patientId)
      .then((d) => alive && setRecords(d || []))
      .catch((err) => {
        if (!alive) return;
        if (err?.response?.status === 403) {
          setForbidden(true);
        } else {
          setError(errorMessage(err, "Failed to load records"));
        }
      })
      .finally(() => alive && setLoading(false));
    return () => { alive = false; };
  }, [patientId]);

  if (loading) return <Loader />;

  return (
    <div className="stack">
      <div>
        <Link to="/doctor/patients" className="muted">← Back to patients</Link>
        <h1 className="page-title" style={{ marginTop: 6 }}>Patient Records</h1>
      </div>
      {forbidden ? (
        <ErrorMessage>
          You don't have permission to view this patient's records. Access may have been revoked.
        </ErrorMessage>
      ) : (
        <>
          <ErrorMessage>{error}</ErrorMessage>
          {records.length === 0 ? (
            <EmptyState>No records uploaded for this patient yet.</EmptyState>
          ) : (
            <RecordTable records={records} showDoctor={false} />
          )}
        </>
      )}
    </div>
  );
}
