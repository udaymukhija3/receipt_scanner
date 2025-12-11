import axios from 'axios';

export const api = axios.create({
    baseURL: '/api', // Proxy will handle this
    headers: {
        'Content-Type': 'application/json',
    },
});

api.interceptors.response.use(
    (response) => response,
    (error) => {
        console.error('API Error:', error);
        return Promise.reject(error);
    }
);
