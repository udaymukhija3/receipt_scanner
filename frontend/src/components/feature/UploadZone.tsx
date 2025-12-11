import { useCallback, useState } from 'react';
import { Upload, FileImage, Loader2 } from 'lucide-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { uploadReceipt } from '../../api/receipts';
import { cn } from '../../lib/utils';
import { Button } from '../ui/Button';

export const UploadZone = () => {
    const [isDragging, setIsDragging] = useState(false);
    const queryClient = useQueryClient();

    // Hardcoded User ID 1 for MVP Slice 1
    const USER_ID = 1;

    const mutation = useMutation({
        mutationFn: (file: File) => uploadReceipt(file, USER_ID),
        onSuccess: () => {
            // Invalidate query to refresh list
            queryClient.invalidateQueries({ queryKey: ['receipts'] });
        },
    });

    const handleDragOver = useCallback((e: React.DragEvent) => {
        e.preventDefault();
        setIsDragging(true);
    }, []);

    const handleDragLeave = useCallback((e: React.DragEvent) => {
        e.preventDefault();
        setIsDragging(false);
    }, []);

    const handleDrop = useCallback((e: React.DragEvent) => {
        e.preventDefault();
        setIsDragging(false);

        if (e.dataTransfer.files && e.dataTransfer.files[0]) {
            const file = e.dataTransfer.files[0];
            if (file.type.startsWith('image/')) {
                mutation.mutate(file);
            } else {
                alert('Please upload an image file');
            }
        }
    }, [mutation]);

    const handleFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
        if (e.target.files && e.target.files[0]) {
            mutation.mutate(e.target.files[0]);
        }
    };

    return (
        <div
            onDragOver={handleDragOver}
            onDragLeave={handleDragLeave}
            onDrop={handleDrop}
            className={cn(
                "relative rounded-xl border-dashed border-2 p-10 transition-all duration-200 text-center",
                isDragging
                    ? "border-blue-500 bg-blue-50/50 scale-[0.99]"
                    : "border-slate-200 hover:border-slate-300 hover:bg-slate-50",
                mutation.isPending && "opacity-50 pointer-events-none"
            )}
        >
            <div className="flex flex-col items-center justify-center space-y-4">
                <div className="p-4 rounded-full bg-slate-100">
                    {mutation.isPending ? (
                        <Loader2 className="w-8 h-8 text-blue-500 animate-spin" />
                    ) : (
                        <Upload className="w-8 h-8 text-slate-500" />
                    )}
                </div>

                <div className="space-y-1">
                    <p className="text-lg font-medium">
                        {mutation.isPending ? 'Uploading...' : 'Drop your receipt here'}
                    </p>
                    <p className="text-sm text-slate-500">
                        or click to browse
                    </p>
                </div>

                <input
                    type="file"
                    id="file-upload"
                    className="hidden"
                    accept="image/*"
                    onChange={handleFileSelect}
                />
                <label htmlFor="file-upload" className="cursor-pointer">
                    <Button variant="outline" size="sm" type="button">
                        Browse Files
                    </Button>
                </label>
            </div>
        </div>
    );
};
