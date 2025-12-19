package com.project.receiptscanner.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ExtractionResult {
    private String merchantName;
    private double merchantConfidence;

    private BigDecimal totalAmount;
    private double totalConfidence;

    private LocalDate date;
    private double dateConfidence;

    private BigDecimal taxAmount;
    private double taxConfidence;

    private List<LineItem> lineItems;
    private double lineItemsConfidence;

    private List<ValidationIssue> validationIssues;
    private boolean requiresManualReview;

    private long processingTimeMs;

    public ExtractionResult() {
        this.lineItems = new ArrayList<>();
        this.validationIssues = new ArrayList<>();
    }

    public String getMerchantName() {
        return merchantName;
    }

    public void setMerchantName(String merchantName) {
        this.merchantName = merchantName;
    }

    public double getMerchantConfidence() {
        return merchantConfidence;
    }

    public void setMerchantConfidence(double merchantConfidence) {
        this.merchantConfidence = merchantConfidence;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public double getTotalConfidence() {
        return totalConfidence;
    }

    public void setTotalConfidence(double totalConfidence) {
        this.totalConfidence = totalConfidence;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public double getDateConfidence() {
        return dateConfidence;
    }

    public void setDateConfidence(double dateConfidence) {
        this.dateConfidence = dateConfidence;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public double getTaxConfidence() {
        return taxConfidence;
    }

    public void setTaxConfidence(double taxConfidence) {
        this.taxConfidence = taxConfidence;
    }

    public List<LineItem> getLineItems() {
        return lineItems;
    }

    public void setLineItems(List<LineItem> lineItems) {
        this.lineItems = lineItems;
    }

    public double getLineItemsConfidence() {
        return lineItemsConfidence;
    }

    public void setLineItemsConfidence(double lineItemsConfidence) {
        this.lineItemsConfidence = lineItemsConfidence;
    }

    public List<ValidationIssue> getValidationIssues() {
        return validationIssues;
    }

    public void setValidationIssues(List<ValidationIssue> validationIssues) {
        this.validationIssues = validationIssues;
    }

    public boolean isRequiresManualReview() {
        return requiresManualReview;
    }

    public void setRequiresManualReview(boolean requiresManualReview) {
        this.requiresManualReview = requiresManualReview;
    }

    public long getProcessingTimeMs() {
        return processingTimeMs;
    }

    public void setProcessingTimeMs(long processingTimeMs) {
        this.processingTimeMs = processingTimeMs;
    }

    public static ExtractionResultBuilder builder() {
        return new ExtractionResultBuilder();
    }

    public static class ExtractionResultBuilder {
        private String merchantName;
        private double merchantConfidence;
        private BigDecimal totalAmount;
        private double totalConfidence;
        private LocalDate date;
        private double dateConfidence;
        private BigDecimal taxAmount;
        private double taxConfidence;
        private List<LineItem> lineItems = new ArrayList<>();
        private double lineItemsConfidence;
        private List<ValidationIssue> validationIssues = new ArrayList<>();
        private boolean requiresManualReview;
        private long processingTimeMs;

        public ExtractionResultBuilder merchantName(String merchantName) {
            this.merchantName = merchantName;
            return this;
        }

        public ExtractionResultBuilder merchantConfidence(double merchantConfidence) {
            this.merchantConfidence = merchantConfidence;
            return this;
        }

        public ExtractionResultBuilder totalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public ExtractionResultBuilder totalConfidence(double totalConfidence) {
            this.totalConfidence = totalConfidence;
            return this;
        }

        public ExtractionResultBuilder date(LocalDate date) {
            this.date = date;
            return this;
        }

        public ExtractionResultBuilder dateConfidence(double dateConfidence) {
            this.dateConfidence = dateConfidence;
            return this;
        }

        public ExtractionResultBuilder taxAmount(BigDecimal taxAmount) {
            this.taxAmount = taxAmount;
            return this;
        }

        public ExtractionResultBuilder taxConfidence(double taxConfidence) {
            this.taxConfidence = taxConfidence;
            return this;
        }

        public ExtractionResultBuilder lineItems(List<LineItem> lineItems) {
            this.lineItems = lineItems;
            return this;
        }

        public ExtractionResultBuilder lineItemsConfidence(double lineItemsConfidence) {
            this.lineItemsConfidence = lineItemsConfidence;
            return this;
        }

        public ExtractionResultBuilder validationIssues(List<ValidationIssue> validationIssues) {
            this.validationIssues = validationIssues;
            return this;
        }

        public ExtractionResultBuilder requiresManualReview(boolean requiresManualReview) {
            this.requiresManualReview = requiresManualReview;
            return this;
        }

        public ExtractionResultBuilder processingTimeMs(long processingTimeMs) {
            this.processingTimeMs = processingTimeMs;
            return this;
        }

        public ExtractionResult build() {
            ExtractionResult result = new ExtractionResult();
            result.setMerchantName(merchantName);
            result.setMerchantConfidence(merchantConfidence);
            result.setTotalAmount(totalAmount);
            result.setTotalConfidence(totalConfidence);
            result.setDate(date);
            result.setDateConfidence(dateConfidence);
            result.setTaxAmount(taxAmount);
            result.setTaxConfidence(taxConfidence);
            result.setLineItems(lineItems);
            result.setLineItemsConfidence(lineItemsConfidence);
            result.setValidationIssues(validationIssues);
            result.setRequiresManualReview(requiresManualReview);
            result.setProcessingTimeMs(processingTimeMs);
            return result;
        }
    }

    public static class LineItem {
        private String description;
        private BigDecimal unitPrice;
        private int quantity;
        private BigDecimal totalPrice;
        private double confidence;

        public LineItem() {
        }

        public LineItem(String description, BigDecimal unitPrice, int quantity, BigDecimal totalPrice,
                double confidence) {
            this.description = description;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
            this.totalPrice = totalPrice;
            this.confidence = confidence;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public void setUnitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }

        public BigDecimal getTotalPrice() {
            return totalPrice;
        }

        public void setTotalPrice(BigDecimal totalPrice) {
            this.totalPrice = totalPrice;
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }
    }

    public static class ValidationIssue {
        private String field;
        private String issueType;
        private String message;

        public ValidationIssue() {
        }

        public ValidationIssue(String field, String issueType, String message) {
            this.field = field;
            this.issueType = issueType;
            this.message = message;
        }

        public String getField() {
            return field;
        }

        public void setField(String field) {
            this.field = field;
        }

        public String getIssueType() {
            return issueType;
        }

        public void setIssueType(String issueType) {
            this.issueType = issueType;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
