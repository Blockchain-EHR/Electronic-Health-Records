import api from "./client.js";

export async function loginRequest({ email, password }) {
  const { data } = await api.post("/api/auth/login", {
    email,
    password,
  });

  return data;
}

export async function registerRequest({
                                        fullName,
                                        email,
                                        password,
                                        role,
                                        walletAddress,
                                      }) {
  const { data } = await api.post("/api/auth/register", {
    fullName,
    email,
    password,
    role,
    walletAddress,
  });

  return data;
}