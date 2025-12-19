package com.project.receiptscanner.service.ocr;

import com.project.receiptscanner.dto.OcrResult;

public interface OcrService {

    /**
     * Performs OCR on an image from the given URL
     *
     * @param imageUrl URL to the receipt image (S3/MinIO)
     * @return OCR result with extracted text and confidence scores
     * @throws OcrException if OCR processing fails
     */
    OcrResult performOcr(String imageUrl) throws OcrException;

    /**
     * Health check for the OCR service
     *
     * @return true if service is healthy
     */
    boolean isHealthy();
}
