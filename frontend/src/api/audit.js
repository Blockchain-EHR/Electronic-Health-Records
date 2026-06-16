import api from "./client.js";

export async function getMyAuditLogs() {
  const { data } = await api.get("/api/audit-logs/me");
  return data;
}
