import { useState } from "react";
import BlockchainBadge from "./BlockchainBadge.jsx";
import { downloadRecordBlob, verifyRecord } from "../api/records.js";
import { errorMessage } from "../api/client.js";

function formatDate(value) {
  if (!value) return "-";
  try {
    return new Date(value).toLocaleString();
  } catch {
    return value;
  }
}

export default function RecordTable({ records, showDoctor = true }) {
  const [busyId, setBusyId] = useState(null);
  const [verifications, setVerifications] = useState({});
  const [errors, setErrors] = useState({});

  async function openRecord(record, mode) {
    setBusyId(record.id);
    setErrors((e) => ({ ...e, [record.id]: null }));
    try {
      const res = await downloadRecordBlob(record.id);
      const blob = res.data;
      const url = URL.createObjectURL(blob);
      if (mode === "view") {
        window.open(url, "_blank", "noopener");
      } else {
        const a = document.createElement("a");
        a.href = url;
        a.download = record.fileName || "record";
        document.body.appendChild(a);
        a.click();
        a.remove();
      }
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch (err) {
      setErrors((e) => ({ ...e, [record.id]: errorMessage(err, "Failed to load file") }));
    } finally {
      setBusyId(null);
    }
  }

  async function onVerify(record) {
    setBusyId(record.id);
    setErrors((e) => ({ ...e, [record.id]: null }));
    try {
      const result = await verifyRecord(record.id);
      setVerifications((v) => ({ ...v, [record.id]: result }));
    } catch (err) {
      setErrors((e) => ({ ...e, [record.id]: errorMessage(err, "Verification failed") }));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>File</th>
            <th>Type</th>
            {showDoctor && <th>Doctor</th>}
            <th>Created</th>
            <th>Blockchain</th>
            <th style={{ width: 260 }}>Actions</th>
          </tr>
        </thead>
        <tbody>
          {records.map((r) => {
            const verification = verifications[r.id];
            const err = errors[r.id];
            return (
              <tr key={r.id}>
                <td>{r.fileName}</td>
                <td>{r.recordType}</td>
                {showDoctor && <td>{r.doctorFullName || "-"}</td>}
                <td>{formatDate(r.createdAt)}</td>
                <td><BlockchainBadge status={r.blockchainStatus} /></td>
                <td>
                  <div className="row">
                    <button
                      className="secondary small"
                      disabled={busyId === r.id}
                      onClick={() => openRecord(r, "view")}
                    >
                      View
                    </button>
                    <button
                      className="secondary small"
                      disabled={busyId === r.id}
                      onClick={() => openRecord(r, "download")}
                    >
                      Download
                    </button>
                    <button
                      className="secondary small"
                      disabled={busyId === r.id}
                      onClick={() => onVerify(r)}
                    >
                      Verify
                    </button>
                  </div>
                  {err && <div className="muted" style={{ color: "var(--danger)", marginTop: 6 }}>{err}</div>}
                  {verification && (
                    <div className="muted" style={{ marginTop: 6 }}>
                      File integrity:{" "}
                      <strong style={{ color: verification.fileIntegrityValid ? "var(--success)" : "var(--danger)" }}>
                        {verification.fileIntegrityValid ? "Valid" : "Invalid"}
                      </strong>
                      {" · "}On chain:{" "}
                      <strong style={{ color: verification.existsOnBlockchain ? "var(--success)" : "var(--muted)" }}>
                        {verification.existsOnBlockchain ? "Yes" : "No"}
                      </strong>
                      {" · "}Fully verified:{" "}
                      <strong style={{ color: verification.fullyVerified ? "var(--success)" : "var(--warning)" }}>
                        {verification.fullyVerified ? "Yes" : "No"}
                      </strong>
                    </div>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
