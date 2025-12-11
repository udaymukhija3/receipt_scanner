import { useQuery } from '@tanstack/react-query';
import { getReceipts } from '../../api/receipts';
import { Card, CardContent } from '../ui/Card';
import { Badge } from '../ui/Badge';
import { Loader2, Receipt as ReceiptIcon, DollarSign, Calendar } from 'lucide-react';
import { Receipt } from '../../types';
import { cn } from '../../lib/utils';

export const ReceiptFeed = () => {
    // Hardcoded User ID 1 for MVP
    const USER_ID = 1;

    const { data: receipts, isLoading, error } = useQuery({
        queryKey: ['receipts', USER_ID],
        queryFn: () => getReceipts(USER_ID),
        refetchInterval: 3000, // Poll every 3 seconds to update status
    });

    if (isLoading) {
        return (
            <div className="flex justify-center p-8">
                <Loader2 className="w-8 h-8 animate-spin text-slate-400" />
            </div>
        )
    }

    if (error) {
        return (
            <div className="p-4 text-red-500 bg-red-50 rounded-lg">
                Failed to load receipts. Is the backend running?
            </div>
        )
    }

    if (!receipts?.length) {
        return (
            <div className="text-center py-12 text-slate-500">
                <ReceiptIcon className="w-12 h-12 mx-auto mb-3 opacity-20" />
                <p>No receipts yet. Upload one above!</p>
            </div>
        )
    }

    return (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {receipts.map((receipt) => (
                <ReceiptCard key={receipt.id} receipt={receipt} />
            ))}
        </div>
    );
};

const ReceiptCard = ({ receipt }: { receipt: Receipt }) => {
    const statusVariant = {
        'PENDING': 'default',
        'PROCESSING': 'warning',
        'COMPLETED': 'success',
        'FAILED': 'error',
    }[receipt.status] as any;

    return (
        <Card className="overflow-hidden bg-white/50 hover:bg-white transition-colors">
            <CardContent className="p-4 space-y-3">
                <div className="flex items-start justify-between">
                    <div className="flex items-center space-x-3">
                        <div className="w-10 h-10 rounded-lg bg-orange-100 flex items-center justify-center">
                            <ReceiptIcon className="w-5 h-5 text-orange-600" />
                        </div>
                        <div>
                            <p className="font-semibold text-sm">
                                {receipt.merchantName || 'Unknown Merchant'}
                            </p>
                            <p className="text-xs text-slate-500 truncate max-w-[150px]">
                                ID: {receipt.id}
                            </p>
                        </div>
                    </div>
                    <Badge variant={statusVariant}>
                        {receipt.status}
                    </Badge>
                </div>

                <div className="grid grid-cols-2 gap-2 pt-2 text-sm">
                    <div className="flex items-center text-slate-600">
                        <DollarSign className="w-4 h-4 mr-1 opacity-70" />
                        <span>{receipt.totalAmount ? `$${receipt.totalAmount.toFixed(2)}` : '--'}</span>
                    </div>
                    <div className="flex items-center text-slate-600">
                        <Calendar className="w-4 h-4 mr-1 opacity-70" />
                        <span>{receipt.purchaseDate || '--'}</span>
                    </div>
                </div>
            </CardContent>
        </Card>
    )
}
