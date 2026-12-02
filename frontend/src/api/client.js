import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '';

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('thc_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export function extractErrorMessage(err, fallback = 'Request failed. Please try again.') {
  const data = err?.response?.data;
  if (data?.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
    const first = Object.values(data.fieldErrors)[0];
    if (first) return first;
  }
  if (data?.message) return data.message;
  if (err?.message) return err.message;
  return fallback;
}

export async function downloadAuthorizedFile(url, filename) {
  const response = await apiClient.get(url, { responseType: 'blob' });
  const blobUrl = window.URL.createObjectURL(new Blob([response.data]));
  const link = document.createElement('a');
  link.href = blobUrl;
  link.setAttribute('download', filename);
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(blobUrl);
}

export const authApi = {
  register: (payload) => apiClient.post('/api/auth/register', payload).then((r) => r.data),
  login: (payload) => apiClient.post('/api/auth/login', payload).then((r) => r.data),
  me: () => apiClient.get('/api/auth/me').then((r) => r.data),
};

export const doctorApi = {
  list: (params) => apiClient.get('/api/doctors', { params }).then((r) => r.data),
  getById: (id) => apiClient.get(`/api/doctors/${id}`).then((r) => r.data),
  getSlots: (doctorId, fromDate) =>
    apiClient.get(`/api/doctors/${doctorId}/slots`, { params: fromDate ? { fromDate } : {} }).then((r) => r.data),
  getMyProfile: () => apiClient.get('/api/doctors/me').then((r) => r.data),
  updateMyProfile: (payload) => apiClient.put('/api/doctors/me', payload).then((r) => r.data),
  getMySlots: () => apiClient.get('/api/doctors/me/slots').then((r) => r.data),
  addSlot: (payload) => apiClient.post('/api/doctors/me/slots', payload).then((r) => r.data),
  deleteSlot: (slotId) => apiClient.delete(`/api/doctors/me/slots/${slotId}`),
};

export const patientApi = {
  getMyProfile: () => apiClient.get('/api/patients/me').then((r) => r.data),
  updateMyProfile: (payload) => apiClient.put('/api/patients/me', payload).then((r) => r.data),
  getById: (patientId) => apiClient.get(`/api/patients/${patientId}`).then((r) => r.data),
};

export const appointmentApi = {
  listMine: () => apiClient.get('/api/appointments').then((r) => r.data),
  book: (payload) => apiClient.post('/api/appointments', payload).then((r) => r.data),
  cancel: (id, reason) => apiClient.post(`/api/appointments/${id}/cancel`, { reason }).then((r) => r.data),
};

export const consultationApi = {
  listMine: () => apiClient.get('/api/consultations').then((r) => r.data),
  getByRoom: (roomToken) => apiClient.get(`/api/consultations/room/${roomToken}`).then((r) => r.data),
  start: (id) => apiClient.post(`/api/consultations/${id}/start`).then((r) => r.data),
  complete: (id, clinicalNotes) =>
    apiClient.post(`/api/consultations/${id}/complete`, { clinicalNotes }).then((r) => r.data),
};

export const prescriptionApi = {
  listMine: () => apiClient.get('/api/prescriptions').then((r) => r.data),
  create: (payload) => apiClient.post('/api/prescriptions', payload).then((r) => r.data),
  downloadPdf: (id, rxNumber) => downloadAuthorizedFile(`/api/prescriptions/${id}/pdf`, `${rxNumber}.pdf`),
};

export const messageApi = {
  getThread: (consultationId) => apiClient.get(`/api/messages/consultation/${consultationId}`).then((r) => r.data),
  sendText: (consultationId, body) =>
    apiClient.post(`/api/messages/consultation/${consultationId}`, { body }).then((r) => r.data),
  sendWithAttachment: (consultationId, body, file) => {
    const form = new FormData();
    if (body) form.append('body', body);
    form.append('file', file);
    return apiClient
      .post(`/api/messages/consultation/${consultationId}/attachment`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      .then((r) => r.data);
  },
  markRead: (consultationId) => apiClient.post(`/api/messages/consultation/${consultationId}/read`).then((r) => r.data),
  downloadAttachment: (messageId, filename) =>
    downloadAuthorizedFile(`/api/messages/${messageId}/attachment`, filename || 'attachment'),
};

export const billingApi = {
  getPolicy: () => apiClient.get('/api/billing/policy').then((r) => r.data),
  listPayments: () => apiClient.get('/api/billing/payments').then((r) => r.data),
  checkout: (paymentId, payload) =>
    apiClient.post(`/api/billing/payments/${paymentId}/checkout`, payload).then((r) => r.data),
  refund: (paymentId) => apiClient.post(`/api/billing/payments/${paymentId}/refund`).then((r) => r.data),
  downloadReceipt: (paymentId, invoiceNumber) =>
    downloadAuthorizedFile(`/api/billing/payments/${paymentId}/receipt`, `${invoiceNumber}-receipt.pdf`),
};

export const adminApi = {
  getOverview: () => apiClient.get('/api/admin/overview').then((r) => r.data),
  listUsers: () => apiClient.get('/api/admin/users').then((r) => r.data),
  setUserActive: (userId, active) =>
    apiClient.patch(`/api/admin/users/${userId}/active`, null, { params: { active } }).then((r) => r.data),
  listDoctors: () => apiClient.get('/api/admin/doctors').then((r) => r.data),
  verifyDoctor: (doctorId, status) =>
    apiClient.patch(`/api/admin/doctors/${doctorId}/verification`, { status }).then((r) => r.data),
  getFeePolicy: () => apiClient.get('/api/admin/fee-policy').then((r) => r.data),
  updateFeePolicy: (payload) => apiClient.put('/api/admin/fee-policy', payload).then((r) => r.data),
  listPayments: () => apiClient.get('/api/admin/payments').then((r) => r.data),
  exportAuditCsv: () => downloadAuthorizedFile('/api/admin/audit-logs/export', 'thc-audit-report.csv'),
};
