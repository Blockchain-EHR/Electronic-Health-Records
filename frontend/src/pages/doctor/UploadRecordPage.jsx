import { useEffect, useState } from "react";
import { getAccessiblePatients } from "../../api/access.js";
import { uploadRecord, RECORD_TYPES } from "../../api/records.js";
import { errorMessage } from "../../api/client.js";
import Loader from "../../components/Loader.jsx";
import ErrorMessage, { SuccessMessage } from "../../components/ErrorMessage.jsx";

export default function UploadRecordPage() {
  const [patients, setPatients] = useState([]);
  const [loadingPatients, setLoadingPatients] = useState(true);
  const [patientId, setPatientId] = useState("");
  const [recordType, setRecordType] = useState("LAB");
  const [file, setFile] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);

  useEffect(() => {
    getAccessiblePatients()
      .then((d) => setPatients(d || []))
      .catch((err) => setError(errorMessage(err, "Failed to load patients")))
      .finally(() => setLoadingPatients(false));
  }, []);

  async function onSubmit(e) {
    e.preventDefault();
    setError(null);
    setSuccess(null);
    if (!file) {
      setError("Please choose a file to upload.");
      return;
    }
    setSubmitting(true);
    try {
      await uploadRecord({ patientId, recordType, file });
      setSuccess("Record uploaded successfully.");
      setFile(null);
      e.target.reset();
    } catch (err) {
      setError(errorMessage(err, "Upload failed"));
    } finally {
      setSubmitting(false);
    }
  }

  if (loadingPatients) return <Loader />;

  return (
    <div className="stack">
      <h1 className="page-title">Upload Medical Record</h1>
      <ErrorMessage>{error}</ErrorMessage>
      <SuccessMessage>{success}</SuccessMessage>

      {patients.length === 0 ? (
        <div className="empty">No patients have granted you access yet.</div>
      ) : (
        <form className="form card" onSubmit={onSubmit}>
          <label>
            Patient
            <select
              required
              value={patientId}
              onChange={(e) => setPatientId(e.target.value)}
            >
              <option value="">Select a patient...</option>
              {patients.map((p) => (
                <option key={p.patientId} value={p.patientId}>
                  {p.patientFullName}
                </option>
              ))}
            </select>
          </label>
          <label>
            Record type
            <select value={recordType} onChange={(e) => setRecordType(e.target.value)}>
              {RECORD_TYPES.map((t) => (
                <option key={t} value={t}>{t}</option>
              ))}
            </select>
          </label>
          <label>
            File
            <input
              type="file"
              onChange={(e) => setFile(e.target.files?.[0] || null)}
              required
            />
          </label>
          <button type="submit" disabled={submitting}>
            {submitting ? "Uploading..." : "Upload"}
          </button>
        </form>
      )}
    </div>
  );
}
