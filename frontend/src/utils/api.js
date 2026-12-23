import axios from 'axios';

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '';

const getToken = () => {
    try {
        return JSON.parse(localStorage.getItem('user'))?.token || null;
    } catch (e) {
        return null;
    }
};

// The saved login is no longer valid (expired token or changed server key): log in again.
const endSession = () => {
    localStorage.removeItem('user');
    localStorage.removeItem('userAlias');
    window.location.assign('/');
};

/** Like fetch(), but calls the backend address and sends the login token. */
export async function apiFetch(path, options = {}) {
    const token = getToken();
    const headers = { ...options.headers };
    if (token) headers.Authorization = `Bearer ${token}`;

    const response = await fetch(`${BASE_URL}${path}`, { ...options, headers });
    if (response.status === 401 && token) endSession();
    return response;
}

/** Gives every axios call the same address, token and expired-login handling. */
export function setupAxios() {
    axios.defaults.baseURL = BASE_URL;

    axios.interceptors.request.use((config) => {
        const token = getToken();
        if (token) config.headers.Authorization = `Bearer ${token}`;
        return config;
    });

    axios.interceptors.response.use(
        (response) => response,
        (error) => {
            if (error.response?.status === 401 && getToken()) endSession();
            return Promise.reject(error);
        }
    );
}
