import api from "./client.js";

export async function getMe() {
  const { data } = await api.get("/api/users/me");
  return data;
}

export async function getDoctors() {
  const { data } = await api.get("/api/users/doctors");
  return data;
}
