import { useQuery } from '@tanstack/react-query';
import { Card, CardContent } from '../ui/Card';
import { TrendingUp, Loader2 } from 'lucide-react';
import { api } from '../../api/axios';

interface CategorySpend {
    categoryName: string;
    totalSpent: number;
}

export const AnalyticsDashboard = ({ userId }: { userId: number }) => {
    const { data: spending, isLoading, error } = useQuery<CategorySpend[]>({
        queryKey: ['analytics', userId],
        queryFn: async () => {
            const response = await api.get<CategorySpend[]>(`/analytics/spending-by-category?userId=${userId}`);
            return response.data;
        },
    });

    if (isLoading) {
        return (
            <Card>
                <CardContent className="p-6 flex justify-center">
                    <Loader2 className="w-8 h-8 animate-spin text-slate-400" />
                </CardContent>
            </Card>
        );
    }

    if (error || !spending) {
        return (
            <Card>
                <CardContent className="p-6">
                    <p className="text-slate-500 text-center">No spending data available yet.</p>
                </CardContent>
            </Card>
        );
    }

    if (spending.length === 0) {
        return (
            <Card>
                <CardContent className="p-6">
                    <p className="text-slate-500 text-center">Upload some receipts to see spending analytics!</p>
                </CardContent>
            </Card>
        );
    }

    const maxSpend = Math.max(...spending.map(s => s.totalSpent));

    return (
        <Card>
            <CardContent className="p-6">
                <h3 className="text-lg font-semibold mb-4 flex items-center">
                    <TrendingUp className="w-5 h-5 mr-2 text-green-600" />
                    Spending by Category
                </h3>
                <div className="space-y-3">
                    {spending.map((item) => {
                        const percentage = (item.totalSpent / maxSpend) * 100;
                        return (
                            <div key={item.categoryName} className="space-y-1">
                                <div className="flex justify-between text-sm">
                                    <span className="font-medium text-slate-700">{item.categoryName}</span>
                                    <span className="text-slate-600">${item.totalSpent.toFixed(2)}</span>
                                </div>
                                <div className="h-2 bg-slate-100 rounded-full overflow-hidden">
                                    <div
                                        className="h-full bg-gradient-to-r from-orange-400 to-orange-500 rounded-full transition-all duration-500"
                                        style={{ width: `${percentage}%` }}
                                    />
                                </div>
                            </div>
                        );
                    })}
                </div>
            </CardContent>
        </Card>
    );
};
