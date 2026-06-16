const COLOR = {
  CONFIRMED: "green",
  PENDING: "yellow",
  FAILED: "red",
  NOT_SUBMITTED: "gray",
};

export default function BlockchainBadge({ status }) {
  const color = COLOR[status] || "gray";
  return <span className={`badge ${color}`}>{status || "UNKNOWN"}</span>;
}
