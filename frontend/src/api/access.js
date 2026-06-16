import api from "./client.js";

export async function getMyGrantedDoctors() {
  const { data } = await api.get("/api/access-grants/me");
  return data;
}

export async function getAccessiblePatients() {
  const { data } = await api.get("/api/access-grants/patients");
  return data;
}

export async function grantAccess(doctorUserId) {
  const { data } = await api.post(`/api/access-grants/doctors/${doctorUserId}`);
  return data;
}

export async function revokeAccess(doctorUserId) {
  const { data } = await api.delete(`/api/access-grants/doctors/${doctorUserId}`);
  return data;
}
