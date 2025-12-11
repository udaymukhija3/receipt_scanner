export type ReceiptStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED';

export interface Receipt {
    id: number;
    imageUrl: string;
    merchantName: string | null;
    purchaseDate: string | null;
    totalAmount: number | null;
    status: ReceiptStatus;
    createdAt: string;
}

export interface ReceiptUploadResponse extends Receipt { }
