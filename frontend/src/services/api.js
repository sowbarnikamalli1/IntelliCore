
import axios from 'axios';

// Vite proxy forwards /api to the Spring Boot backend on port 8081.
const BASE_URL = '/api';

// Main Axios instance
const axiosInstance = axios.create({
  baseURL: BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

// Attach access token to protected requests
axiosInstance.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken');

    if (token) {
      config.headers = config.headers || {};
      config.headers.Authorization = `Bearer ${token}`;
    }

    return config;
  },
  (error) => Promise.reject(error)
);

// Token refresh handling
let isRefreshing = false;
let failedQueue = [];

const processQueue = (error, token = null) => {
  failedQueue.forEach(({ resolve, reject }) => {
    if (error) {
      reject(error);
    } else {
      resolve(token);
    }
  });

  failedQueue = [];
};

axiosInstance.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;

    // Do not attempt refresh for login, registration, or refresh requests.
    const isAuthRequest =
      originalRequest?.url?.includes('/auth/login') ||
      originalRequest?.url?.includes('/auth/register') ||
      originalRequest?.url?.includes('/auth/refresh');

    if (
      error.response?.status !== 401 ||
      !originalRequest ||
      originalRequest._retry ||
      isAuthRequest
    ) {
      return Promise.reject(error);
    }

    if (isRefreshing) {
      return new Promise((resolve, reject) => {
        failedQueue.push({ resolve, reject });
      }).then((token) => {
        originalRequest.headers = originalRequest.headers || {};
        originalRequest.headers.Authorization = `Bearer ${token}`;

        return axiosInstance(originalRequest);
      });
    }

    originalRequest._retry = true;
    isRefreshing = true;

    const refreshToken = localStorage.getItem('refreshToken');

    if (!refreshToken) {
      processQueue(error, null);
      isRefreshing = false;

      localStorage.removeItem('accessToken');
      localStorage.removeItem('refreshToken');
      localStorage.removeItem('user');

      window.location.href = '/login';

      return Promise.reject(error);
    }

    try {
      // Use plain Axios to avoid triggering the response interceptor again.
      const response = await axios.post(
        `${BASE_URL}/auth/refresh`,
        { refreshToken },
        { headers: { 'Content-Type': 'application/json' } }
      );

      const { accessToken, refreshToken: newRefreshToken } = response.data;

      if (!accessToken) {
        throw new Error('The refresh response did not contain an access token.');
      }

      localStorage.setItem('accessToken', accessToken);

      if (newRefreshToken) {
        localStorage.setItem('refreshToken', newRefreshToken);
      }

      axiosInstance.defaults.headers.common.Authorization =
        `Bearer ${accessToken}`;

      originalRequest.headers = originalRequest.headers || {};
      originalRequest.headers.Authorization = `Bearer ${accessToken}`;

      processQueue(null, accessToken);
      isRefreshing = false;

      return axiosInstance(originalRequest);
    } catch (refreshError) {
      processQueue(refreshError, null);
      isRefreshing = false;

      localStorage.removeItem('accessToken');
      localStorage.removeItem('refreshToken');
      localStorage.removeItem('user');

      window.location.href = '/login';

      return Promise.reject(refreshError);
    }
  }
);

// Authentication APIs
export const authAPI = {
  register: (data) =>
    axiosInstance.post('/auth/register', data),

  login: (data) =>
    axiosInstance.post('/auth/login', {
      usernameOrEmail: data.usernameOrEmail,
      password: data.password,
    }),

  refresh: (refreshToken) =>
    axiosInstance.post('/auth/refresh', { refreshToken }),

  logout: () =>
    axiosInstance.post('/auth/logout'),
};

// User APIs
export const userAPI = {
  getMe: () => axiosInstance.get('/users/me'),

  getAllUsers: () => axiosInstance.get('/users'),

  updateUser: (id, data) =>
    axiosInstance.put(`/users/${id}`, data),
};

// API registry
export const apiDefinitionAPI = {
  create: (data) => axiosInstance.post('/apis', data),

  getAll: () => axiosInstance.get('/apis'),

  getById: (id) => axiosInstance.get(`/apis/${id}`),

  update: (id, data) =>
    axiosInstance.put(`/apis/${id}`, data),

  delete: (id) =>
    axiosInstance.delete(`/apis/${id}`),
};

// API key management
export const apiKeyAPI = {
  create: (data) => axiosInstance.post('/keys', data),

  getAll: () => axiosInstance.get('/keys'),

  revoke: (id) =>
    axiosInstance.delete(`/keys/${id}`),
};

// Analytics
export const analyticsAPI = {
  getOverview: () =>
    axiosInstance.get('/analytics/overview'),

  getTraffic: (hours = 24) =>
    axiosInstance.get(`/analytics/traffic?hours=${hours}`),

  getErrors: (days = 7) =>
    axiosInstance.get(`/analytics/errors?days=${days}`),
};

// Audit logs
export const auditAPI = {
  getLogs: (page = 0, size = 20) =>
    axiosInstance.get(`/audit-logs?page=${page}&size=${size}`),
};

export default axiosInstance;
