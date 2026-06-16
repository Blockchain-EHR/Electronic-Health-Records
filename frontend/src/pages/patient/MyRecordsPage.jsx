import { useEffect, useState } from "react";
import { getMyRecords } from "../../api/records.js";
import { errorMessage } from "../../api/client.js";
import RecordTable from "../../components/RecordTable.jsx";
import Loader from "../../components/Loader.jsx";
import ErrorMessage from "../../components/ErrorMessage.jsx";
import EmptyState from "../../components/EmptyState.jsx";

export default function MyRecordsPage() {
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let alive = true;
    getMyRecords()
      .then((data) => alive && setRecords(data || []))
      .catch((err) => alive && setError(errorMessage(err, "Failed to load records")))
      .finally(() => alive && setLoading(false));
    return () => { alive = false; };
  }, []);

  return (
    <div className="stack">
      <h1 className="page-title">My Medical Records</h1>
      <ErrorMessage>{error}</ErrorMessage>
      {loading ? (
        <Loader />
      ) : records.length === 0 ? (
        <EmptyState>You don't have any medical records yet.</EmptyState>
      ) : (
        <RecordTable records={records} />
      )}
    </div>
  );
}
