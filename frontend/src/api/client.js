import axios from 'axios';

const TOKEN_KEY = 'taskboard_token';
const AUTH_PUBLIC_PATHS = ['/api/auth/login', '/api/auth/register'];

let unauthorizedHandler = null;

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY);
}

export function setOnUnauthorized(handler) {
  unauthorizedHandler = handler;
}

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (!error.response) {
      return Promise.reject({
        status: 0,
        message: 'Không thể kết nối tới máy chủ',
        fieldErrors: {},
      });
    }

    const { status, data } = error.response;
    const requestUrl = error.config?.url || '';
    const isPublicAuthRequest = AUTH_PUBLIC_PATHS.some((path) => requestUrl.includes(path));

    if (status === 401 && !isPublicAuthRequest) {
      clearToken();
      if (typeof unauthorizedHandler === 'function') {
        unauthorizedHandler();
      }
    }

    return Promise.reject({
      status,
      message: data?.message || 'Đã xảy ra lỗi, vui lòng thử lại',
      fieldErrors: data?.fieldErrors && typeof data.fieldErrors === 'object' ? data.fieldErrors : {},
    });
  }
);

export default apiClient;
