package com.project.receiptscanner.service.metrics;

import com.project.receiptscanner.dto.ExtractionResult;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class OcrMetricsCollector {

    private static final Logger log = LoggerFactory.getLogger(OcrMetricsCollector.class);

    private final MeterRegistry meterRegistry;

    // Timers
    private final Timer processingTimer;
    private final Timer ocrTimer;
    private final Timer parsingTimer;

    // Counters
    private final Counter extractionSuccessCounter;
    private final Counter extractionFailureCounter;
    private final Counter manualReviewCounter;

    public OcrMetricsCollector(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;

        // Initialize timers
        this.processingTimer = Timer.builder("receipt.processing.duration")
                .description("Total receipt processing time")
                .tag("component", "processor")
                .register(meterRegistry);

        this.ocrTimer = Timer.builder("receipt.ocr.duration")
                .description("OCR operation duration")
                .tag("component", "ocr")
                .register(meterRegistry);

        this.parsingTimer = Timer.builder("receipt.parsing.duration")
                .description("Parsing operation duration")
                .tag("component", "parser")
                .register(meterRegistry);

        // Initialize counters
        this.extractionSuccessCounter = Counter.builder("receipt.extraction.success")
                .description("Successful receipt extractions")
                .tag("component", "extraction")
                .register(meterRegistry);

        this.extractionFailureCounter = Counter.builder("receipt.extraction.failure")
                .description("Failed receipt extractions")
                .tag("component", "extraction")
                .register(meterRegistry);

        this.manualReviewCounter = Counter.builder("receipt.manual_review.required")
                .description("Receipts requiring manual review")
                .tag("component", "extraction")
                .register(meterRegistry);
    }

    /**
     * Record extraction result with all metrics
     */
    public void recordExtractionResult(ExtractionResult result) {
        try {
            // Record field-level confidence scores
            recordFieldConfidence("merchant", result.getMerchantConfidence());
            recordFieldConfidence("total", result.getTotalConfidence());
            recordFieldConfidence("date", result.getDateConfidence());
            recordFieldConfidence("tax", result.getTaxConfidence());
            recordFieldConfidence("line_items", result.getLineItemsConfidence());

            // Record field extraction success/failure
            recordFieldExtraction("merchant", result.getMerchantName() != null && !result.getMerchantName().isEmpty());
            recordFieldExtraction("total", result.getTotalAmount() != null);
            recordFieldExtraction("date", result.getDate() != null);
            recordFieldExtraction("tax", result.getTaxAmount() != null);
            recordFieldExtraction("line_items", !result.getLineItems().isEmpty());

            // Record overall extraction status
            if (result.isRequiresManualReview()) {
                manualReviewCounter.increment();
                recordExtractionStatus("needs_review");
            } else {
                extractionSuccessCounter.increment();
                recordExtractionStatus("success");
            }

            // Record validation issues
            result.getValidationIssues().forEach(issue ->
                recordValidationIssue(issue.getField(), issue.getIssueType())
            );

            // Record processing time
            if (result.getProcessingTimeMs() > 0) {
                parsingTimer.record(result.getProcessingTimeMs(), TimeUnit.MILLISECONDS);
            }

            log.debug("Recorded metrics for extraction result. Manual review: {}, Issues: {}",
                    result.isRequiresManualReview(), result.getValidationIssues().size());

        } catch (Exception e) {
            log.error("Error recording extraction metrics", e);
        }
    }

    /**
     * Record field-level confidence score
     */
    private void recordFieldConfidence(String field, double confidence) {
        meterRegistry.gauge("receipt.extraction.confidence",
                java.util.List.of(
                        io.micrometer.core.instrument.Tag.of("field", field)
                ),
                confidence);
    }

    /**
     * Record field extraction success/failure
     */
    private void recordFieldExtraction(String field, boolean success) {
        Counter.builder("receipt.field.extracted")
                .description("Field extraction attempts")
                .tag("field", field)
                .tag("success", String.valueOf(success))
                .register(meterRegistry)
                .increment();
    }

    /**
     * Record overall extraction status
     */
    private void recordExtractionStatus(String status) {
        Counter.builder("receipt.extraction.status")
                .description("Receipt extraction status")
                .tag("status", status)
                .register(meterRegistry)
                .increment();
    }

    /**
     * Record validation issues
     */
    private void recordValidationIssue(String field, String issueType) {
        Counter.builder("receipt.validation.issue")
                .description("Validation issues encountered")
                .tag("field", field)
                .tag("issue_type", issueType)
                .register(meterRegistry)
                .increment();
    }

    /**
     * Record OCR failure
     */
    public void recordOcrFailure(String errorType) {
        extractionFailureCounter.increment();

        Counter.builder("receipt.ocr.failure")
                .description("OCR operation failures")
                .tag("error_type", errorType)
                .register(meterRegistry)
                .increment();

        log.warn("Recorded OCR failure: {}", errorType);
    }

    /**
     * Record total processing time
     */
    public void recordProcessingTime(long milliseconds) {
        processingTimer.record(milliseconds, TimeUnit.MILLISECONDS);
    }

    /**
     * Record OCR-specific timing
     */
    public void recordOcrTime(long milliseconds) {
        ocrTimer.record(milliseconds, TimeUnit.MILLISECONDS);
    }

    /**
     * Record ground truth comparison for evaluation
     */
    public void recordGroundTruthComparison(String field, boolean isCorrect, double predictedConfidence) {
        Counter.builder("receipt.ground_truth.comparison")
                .description("Ground truth validation results")
                .tag("field", field)
                .tag("correct", String.valueOf(isCorrect))
                .register(meterRegistry)
                .increment();

        // Track confidence calibration
        meterRegistry.gauge("receipt.confidence.calibration",
                java.util.List.of(
                        io.micrometer.core.instrument.Tag.of("field", field),
                        io.micrometer.core.instrument.Tag.of("correct", String.valueOf(isCorrect))
                ),
                predictedConfidence);

        log.debug("Recorded ground truth comparison for {}: correct={}, confidence={}",
                field, isCorrect, predictedConfidence);
    }

    /**
     * Record model performance metrics
     */
    public void recordModelPerformance(String modelVersion, String metric, double value) {
        meterRegistry.gauge("receipt.model.performance",
                java.util.List.of(
                        io.micrometer.core.instrument.Tag.of("model_version", modelVersion),
                        io.micrometer.core.instrument.Tag.of("metric", metric)
                ),
                value);
    }
}
