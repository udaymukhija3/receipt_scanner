import { api } from './axios';
import { Receipt } from '../types';

export const uploadReceipt = async (file: File, userId: number): Promise<Receipt> => {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('userId', userId.toString());

    const response = await api.post<Receipt>('/receipts/upload', formData, {
        headers: {
            'Content-Type': 'multipart/form-data',
        },
    });
    return response.data;
};

export const getReceipts = async (userId: number): Promise<Receipt[]> => {
    // Assuming there is an endpoint to get all receipts for a user
    // If not, we might need to add one to backend or mock it for now
    // For now, let's assume GET /receipts?userId=1
    const response = await api.get<Receipt[]>(`/receipts?userId=${userId}`);
    return response.data;
};

export const getReceipt = async (id: number): Promise<Receipt> => {
    const response = await api.get<Receipt>(`/receipts/${id}`);
    return response.data;
}
