package com.project.receiptscanner.service.error;

import com.project.receiptscanner.dto.ExtractionResult;
import com.project.receiptscanner.entity.ExtractionError;
import com.project.receiptscanner.entity.Receipt;
import com.project.receiptscanner.repository.ExtractionErrorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ErrorTrackingService {

    private static final Logger log = LoggerFactory.getLogger(ErrorTrackingService.class);

    private final ExtractionErrorRepository errorRepository;

    public ErrorTrackingService(ExtractionErrorRepository errorRepository) {
        this.errorRepository = errorRepository;
    }

    /**
     * Track extraction errors from validation issues
     */
    @Transactional
    public void trackExtractionErrors(Receipt receipt, ExtractionResult extractionResult) {
        if (extractionResult.getValidationIssues() == null || extractionResult.getValidationIssues().isEmpty()) {
            return;
        }

        for (ExtractionResult.ValidationIssue issue : extractionResult.getValidationIssues()) {
            ExtractionError error = new ExtractionError();
            error.setReceipt(receipt);
            error.setErrorCategory(categorizeIssue(issue.getIssueType()));
            error.setErrorType(issue.getIssueType());
            error.setErrorMessage(issue.getMessage());

            // Build error context
            Map<String, Object> context = new HashMap<>();
            context.put("field", issue.getField());
            context.put("extraction_confidence", getFieldConfidence(extractionResult, issue.getField()));
            context.put("ocr_text_length", receipt.getRawOcrText() != null ? receipt.getRawOcrText().length() : 0);
            context.put("requires_manual_review", extractionResult.isRequiresManualReview());
            error.setErrorContext(context);

            error.setRequiresHumanReview(isHighPriority(issue.getIssueType()));
            error.setResolved(false);

            errorRepository.save(error);
        }

        log.info("Tracked {} extraction errors for receipt {}", extractionResult.getValidationIssues().size(),
                receipt.getId());
    }

    /**
     * Track OCR failure
     */
    @Transactional
    public void trackOcrFailure(Receipt receipt, String errorMessage, Exception exception) {
        ExtractionError error = new ExtractionError();
        error.setReceipt(receipt);
        error.setErrorCategory(ExtractionError.ErrorCategory.OCR);
        error.setErrorType("OCR_FAILURE");
        error.setErrorMessage(errorMessage);

        Map<String, Object> context = new HashMap<>();
        context.put("exception_type", exception != null ? exception.getClass().getSimpleName() : "Unknown");
        context.put("exception_message", exception != null ? exception.getMessage() : "No details");
        context.put("image_url", receipt.getImageUrl());
        error.setErrorContext(context);

        error.setRequiresHumanReview(true);
        error.setResolved(false);

        errorRepository.save(error);
        log.error("Tracked OCR failure for receipt {}: {}", receipt.getId(), errorMessage);
    }

    /**
     * Get error analysis report for a time period
     */
    public ErrorAnalysisReport getErrorAnalysis(LocalDateTime since) {
        List<ExtractionError> errors = errorRepository.findByCreatedAtAfter(since);

        Map<String, Long> errorDistribution = errors.stream()
                .collect(Collectors.groupingBy(ExtractionError::getErrorType, Collectors.counting()));

        Map<ExtractionError.ErrorCategory, Long> categoryDistribution = errors.stream()
                .collect(Collectors.groupingBy(ExtractionError::getErrorCategory, Collectors.counting()));

        long requiresReview = errors.stream()
                .filter(ExtractionError::getRequiresHumanReview)
                .count();

        long resolved = errors.stream()
                .filter(ExtractionError::getResolved)
                .count();

        ErrorAnalysisReport report = new ErrorAnalysisReport();
        report.setTotalErrors(errors.size());
        report.setErrorDistribution(errorDistribution);
        report.setCategoryDistribution(categoryDistribution);
        report.setRequiresReviewCount(requiresReview);
        report.setResolvedCount(resolved);
        report.setResolutionRate(errors.isEmpty() ? 0.0 : (double) resolved / errors.size());

        return report;
    }

    /**
     * Mark error as resolved
     */
    @Transactional
    public void resolveError(Long errorId, String resolutionNotes) {
        ExtractionError error = errorRepository.findById(errorId)
                .orElseThrow(() -> new IllegalArgumentException("Error not found: " + errorId));

        error.setResolved(true);
        error.setResolvedAt(LocalDateTime.now());
        error.setResolutionNotes(resolutionNotes);

        errorRepository.save(error);
        log.info("Resolved error {}: {}", errorId, resolutionNotes);
    }

    private ExtractionError.ErrorCategory categorizeIssue(String issueType) {
        return switch (issueType) {
            case "LOW_CONFIDENCE" -> ExtractionError.ErrorCategory.PARSING;
            case "NOT_FOUND" -> ExtractionError.ErrorCategory.PARSING;
            case "MATH_MISMATCH" -> ExtractionError.ErrorCategory.VALIDATION;
            case "FUTURE_DATE" -> ExtractionError.ErrorCategory.VALIDATION;
            case "INVALID_LENGTH" -> ExtractionError.ErrorCategory.VALIDATION;
            default -> ExtractionError.ErrorCategory.SYSTEM;
        };
    }

    private boolean isHighPriority(String issueType) {
        return issueType.equals("NOT_FOUND") ||
                issueType.equals("OCR_FAILURE") ||
                issueType.equals("MATH_MISMATCH");
    }

    private double getFieldConfidence(ExtractionResult result, String field) {
        return switch (field) {
            case "merchant_name" -> result.getMerchantConfidence();
            case "total_amount" -> result.getTotalConfidence();
            case "date" -> result.getDateConfidence();
            case "tax" -> result.getTaxConfidence();
            case "line_items" -> result.getLineItemsConfidence();
            default -> 0.0;
        };
    }

    public static class ErrorAnalysisReport {
        private int totalErrors;
        private Map<String, Long> errorDistribution;
        private Map<ExtractionError.ErrorCategory, Long> categoryDistribution;
        private long requiresReviewCount;
        private long resolvedCount;
        private double resolutionRate;

        // Getters and Setters
        public int getTotalErrors() {
            return totalErrors;
        }

        public void setTotalErrors(int totalErrors) {
            this.totalErrors = totalErrors;
        }

        public Map<String, Long> getErrorDistribution() {
            return errorDistribution;
        }

        public void setErrorDistribution(Map<String, Long> errorDistribution) {
            this.errorDistribution = errorDistribution;
        }

        public Map<ExtractionError.ErrorCategory, Long> getCategoryDistribution() {
            return categoryDistribution;
        }

        public void setCategoryDistribution(Map<ExtractionError.ErrorCategory, Long> categoryDistribution) {
            this.categoryDistribution = categoryDistribution;
        }

        public long getRequiresReviewCount() {
            return requiresReviewCount;
        }

        public void setRequiresReviewCount(long requiresReviewCount) {
            this.requiresReviewCount = requiresReviewCount;
        }

        public long getResolvedCount() {
            return resolvedCount;
        }

        public void setResolvedCount(long resolvedCount) {
            this.resolvedCount = resolvedCount;
        }

        public double getResolutionRate() {
            return resolutionRate;
        }

        public void setResolutionRate(double resolutionRate) {
            this.resolutionRate = resolutionRate;
        }
    }
}
