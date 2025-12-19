package com.project.receiptscanner.service;

import com.project.receiptscanner.dto.ExtractionResult;
import com.project.receiptscanner.dto.OcrResult;
import com.project.receiptscanner.dto.ParsedReceipt;
import com.project.receiptscanner.entity.Receipt;
import com.project.receiptscanner.entity.ReceiptItem;
import com.project.receiptscanner.entity.ReceiptStatus;
import com.project.receiptscanner.repository.ReceiptRepository;
import com.project.receiptscanner.repository.ReceiptItemRepository;
import com.project.receiptscanner.service.error.ErrorTrackingService;
import com.project.receiptscanner.service.metrics.OcrMetricsCollector;
import com.project.receiptscanner.service.ocr.OcrException;
import com.project.receiptscanner.service.ocr.OcrService;
import com.project.receiptscanner.service.parser.EnhancedParsingEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class ReceiptProcessor {

    private static final Logger log = LoggerFactory.getLogger(ReceiptProcessor.class);

    private final ReceiptRepository receiptRepository;
    private final ReceiptItemRepository receiptItemRepository;
    private final OcrService ocrService;
    private final EnhancedParsingEngine enhancedParsingEngine;
    private final OcrMetricsCollector metricsCollector;
    private final ErrorTrackingService errorTrackingService;
    private final AlertService alertService;

    public ReceiptProcessor(
            ReceiptRepository receiptRepository,
            ReceiptItemRepository receiptItemRepository,
            OcrService ocrService,
            EnhancedParsingEngine enhancedParsingEngine,
            OcrMetricsCollector metricsCollector,
            ErrorTrackingService errorTrackingService,
            AlertService alertService) {
        this.receiptRepository = receiptRepository;
        this.receiptItemRepository = receiptItemRepository;
        this.ocrService = ocrService;
        this.enhancedParsingEngine = enhancedParsingEngine;
        this.metricsCollector = metricsCollector;
        this.errorTrackingService = errorTrackingService;
        this.alertService = alertService;
    }

    @Async
    @Transactional
    public void processAsync(Long receiptId) {
        log.info("Starting async processing for receipt ID: {}", receiptId);

        Receipt receipt = receiptRepository.findById(receiptId).orElseThrow();
        long totalStartTime = System.currentTimeMillis();

        try {
            // 1. Perform OCR with Google Cloud Vision (or mock if disabled)
            OcrResult ocrResult;
            try {
                ocrResult = ocrService.performOcr(receipt.getImageUrl());
                log.info("OCR completed for receipt {} with confidence: {}",
                    receiptId, ocrResult.getAverageConfidence());
            } catch (OcrException e) {
                log.error("OCR failed for receipt {}", receiptId, e);
                receipt.setStatus(ReceiptStatus.FAILED);
                receiptRepository.save(receipt);
                metricsCollector.recordOcrFailure("ocr_exception");
                errorTrackingService.trackOcrFailure(receipt, e.getMessage(), e);
                return;
            }

            // 2. Parse extracted text with enhanced parser
            ExtractionResult extractionResult = enhancedParsingEngine.parse(ocrResult);

            log.info("Extraction completed for receipt {}. Merchant: {}, Total: {}, Requires review: {}",
                    receiptId,
                    extractionResult.getMerchantName(),
                    extractionResult.getTotalAmount(),
                    extractionResult.isRequiresManualReview());

            // 3. Update Receipt entity
            receipt.setMerchantName(extractionResult.getMerchantName());
            receipt.setTotalAmount(extractionResult.getTotalAmount());
            receipt.setPurchaseDate(extractionResult.getDate());
            receipt.setRawOcrText(ocrResult.getFullText());

            // Set status based on extraction quality
            if (extractionResult.isRequiresManualReview()) {
                receipt.setStatus(ReceiptStatus.NEEDS_REVIEW);
                log.warn("Receipt {} requires manual review due to: {}",
                    receiptId, extractionResult.getValidationIssues());
            } else {
                receipt.setStatus(ReceiptStatus.COMPLETED);
            }

            // 4. Persist line items
            if (extractionResult.getLineItems() != null && !extractionResult.getLineItems().isEmpty()) {
                List<ReceiptItem> receiptItems = new ArrayList<>();
                for (ExtractionResult.LineItem lineItem : extractionResult.getLineItems()) {
                    ReceiptItem item = new ReceiptItem();
                    item.setReceipt(receipt);
                    item.setRawDescription(lineItem.getDescription());
                    item.setNormalizedName(lineItem.getDescription()); // TODO: Normalize item name
                    item.setQuantity(lineItem.getQuantity());
                    item.setUnitPrice(lineItem.getUnitPrice());
                    item.setTotalPrice(lineItem.getTotalPrice());
                    // TODO: Set category based on item description using ML classification
                    receiptItems.add(item);
                }
                receiptItemRepository.saveAll(receiptItems);
                log.info("Persisted {} line items for receipt {}", receiptItems.size(), receiptId);
            }

            receiptRepository.save(receipt);

            long totalProcessingTime = System.currentTimeMillis() - totalStartTime;
            log.info("Processing completed for receipt ID: {} in {}ms", receiptId, totalProcessingTime);

            // 5. Record metrics and track errors
            metricsCollector.recordExtractionResult(extractionResult);
            metricsCollector.recordProcessingTime(totalProcessingTime);
            errorTrackingService.trackExtractionErrors(receipt, extractionResult);

            // 6. Check Alerts
            try {
                // Convert ExtractionResult to ParsedReceipt for backward compatibility
                ParsedReceipt parsedReceipt = ParsedReceipt.builder()
                        .merchant(extractionResult.getMerchantName())
                        .total(extractionResult.getTotalAmount())
                        .items(new ArrayList<>())
                        .build();
                alertService.checkAlerts(receipt.getUser(), parsedReceipt);
            } catch (Exception e) {
                log.error("Error checking alerts for receipt {}", receiptId, e);
            }

        } catch (Exception e) {
            log.error("Unexpected error processing receipt {}", receiptId, e);
            receipt.setStatus(ReceiptStatus.FAILED);
            receiptRepository.save(receipt);
            metricsCollector.recordOcrFailure("unexpected_exception");
        }
    }
}
