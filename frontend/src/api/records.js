import api from "./client.js";

export async function getMyRecords() {
  const { data } = await api.get("/api/medical-records/me");
  return data;
}

export async function getPatientRecords(patientId) {
  const { data } = await api.get(`/api/medical-records/patient/${patientId}`);
  return data;
}

export async function downloadRecordBlob(recordId) {
  const res = await api.get(`/api/medical-records/${recordId}/download`, {
    responseType: "blob",
  });
  return res;
}

export async function verifyRecord(recordId) {
  const { data } = await api.get(`/api/medical-records/${recordId}/verify`);
  return data;
}

export async function uploadRecord({ patientId, recordType, file }) {
  const form = new FormData();
  form.append("file", file);
  const { data } = await api.post(
    `/api/medical-records?patientId=${encodeURIComponent(
      patientId
    )}&recordType=${encodeURIComponent(recordType)}`,
    form,
    { headers: { "Content-Type": "multipart/form-data" } }
  );
  return data;
}

export const RECORD_TYPES = [
  "LAB",
  "PRESCRIPTION",
  "IMAGING",
  "PATHOLOGY",
  "SURGERY",
  "CONSULTATION",
  "OTHER",
];
