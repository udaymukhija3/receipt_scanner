package com.project.receiptscanner.service.parser;

import com.project.receiptscanner.dto.ExtractionResult;
import com.project.receiptscanner.dto.OcrResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class EnhancedParsingEngine {

    private static final Logger log = LoggerFactory.getLogger(EnhancedParsingEngine.class);

    // Regex patterns for extraction
    private static final Pattern TOTAL_PATTERN = Pattern.compile(
            "(?i)(?:total|amount due|balance)[\\s:$]*(\\d+[,.]?\\d*\\.\\d{2})");
    private static final Pattern TAX_PATTERN = Pattern.compile("(?i)tax[\\s:$]*(\\d+\\.\\d{2})");

    // Date patterns
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("MM/dd/yyyy"),
            DateTimeFormatter.ofPattern("M/d/yyyy"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("MMM d, yyyy"),
            DateTimeFormatter.ofPattern("MMMM d, yyyy"),
            DateTimeFormatter.ofPattern("MM-dd-yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"));

    // Confidence thresholds
    private static final double LOW_CONFIDENCE_THRESHOLD = 0.7;
    private static final double MERCHANT_MIN_CONFIDENCE = 0.75;
    private static final double TOTAL_MIN_CONFIDENCE = 0.80;

    public ExtractionResult parse(OcrResult ocrResult) {
        long startTime = System.currentTimeMillis();
        log.info("Starting enhanced parsing with average OCR confidence: {}", ocrResult.getAverageConfidence());

        ExtractionResult.ExtractionResultBuilder builder = ExtractionResult.builder();
        List<ExtractionResult.ValidationIssue> issues = new ArrayList<>();

        String fullText = ocrResult.getFullText();
        String[] lines = fullText.split("\\n");

        // Extract merchant (assume first line, but validate)
        String merchant = extractMerchant(lines);
        double merchantConfidence = calculateMerchantConfidence(merchant, ocrResult.getAverageConfidence());
        builder.merchantName(merchant);
        builder.merchantConfidence(merchantConfidence);

        if (merchantConfidence < MERCHANT_MIN_CONFIDENCE) {
            issues.add(new ExtractionResult.ValidationIssue(
                    "merchant_name",
                    "LOW_CONFIDENCE",
                    String.format("Merchant confidence %.2f below threshold %.2f",
                            merchantConfidence, MERCHANT_MIN_CONFIDENCE)));
        }

        // Extract total amount
        TotalExtraction totalExtraction = extractTotal(fullText);
        builder.totalAmount(totalExtraction.amount);
        builder.totalConfidence(totalExtraction.confidence);

        if (totalExtraction.amount == null || totalExtraction.amount.compareTo(BigDecimal.ZERO) == 0) {
            issues.add(new ExtractionResult.ValidationIssue(
                    "total_amount",
                    "NOT_FOUND",
                    "Total amount could not be extracted"));
        } else if (totalExtraction.confidence < TOTAL_MIN_CONFIDENCE) {
            issues.add(new ExtractionResult.ValidationIssue(
                    "total_amount",
                    "LOW_CONFIDENCE",
                    String.format("Total confidence %.2f below threshold %.2f",
                            totalExtraction.confidence, TOTAL_MIN_CONFIDENCE)));
        }

        // Extract tax
        TaxExtraction taxExtraction = extractTax(fullText);
        builder.taxAmount(taxExtraction.amount);
        builder.taxConfidence(taxExtraction.confidence);

        // Extract date
        DateExtraction dateExtraction = extractDate(fullText);
        builder.date(dateExtraction.date);
        builder.dateConfidence(dateExtraction.confidence);

        if (dateExtraction.date != null && dateExtraction.date.isAfter(LocalDate.now())) {
            issues.add(new ExtractionResult.ValidationIssue(
                    "date",
                    "FUTURE_DATE",
                    "Receipt date is in the future: " + dateExtraction.date));
        }

        // Extract line items (basic implementation)
        List<ExtractionResult.LineItem> lineItems = extractLineItems(lines, fullText);
        builder.lineItems(lineItems);
        builder.lineItemsConfidence(calculateLineItemsConfidence(lineItems));

        // Validation: Check if line items sum matches total
        if (!lineItems.isEmpty() && totalExtraction.amount != null) {
            BigDecimal lineItemsSum = lineItems.stream()
                    .map(ExtractionResult.LineItem::getTotalPrice)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal expectedTotal = lineItemsSum.add(taxExtraction.amount != null ? taxExtraction.amount
                    : BigDecimal.ZERO);
            BigDecimal difference = totalExtraction.amount.subtract(expectedTotal).abs();

            if (difference.compareTo(new BigDecimal("1.00")) > 0) {
                issues.add(new ExtractionResult.ValidationIssue(
                        "total_amount",
                        "MATH_MISMATCH",
                        String.format("Line items sum to %.2f but total is %.2f (diff: %.2f)",
                                expectedTotal, totalExtraction.amount, difference)));
            }
        }

        builder.validationIssues(issues);
        builder.requiresManualReview(!issues.isEmpty() && issues.stream()
                .anyMatch(issue -> issue.getIssueType().equals("LOW_CONFIDENCE")
                        || issue.getIssueType().equals("NOT_FOUND")));

        builder.processingTimeMs(System.currentTimeMillis() - startTime);

        ExtractionResult result = builder.build();
        log.info("Parsing completed in {}ms. Issues: {}, Requires manual review: {}",
                result.getProcessingTimeMs(), issues.size(), result.isRequiresManualReview());

        return result;
    }

    private String extractMerchant(String[] lines) {
        if (lines.length == 0) {
            return "Unknown";
        }

        // First non-empty line is typically the merchant
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && trimmed.length() > 2) {
                return trimmed;
            }
        }

        return "Unknown";
    }

    private double calculateMerchantConfidence(String merchant, double ocrConfidence) {
        if (merchant == null || merchant.equals("Unknown")) {
            return 0.0;
        }

        // Boost confidence if merchant name has typical characteristics
        double confidence = ocrConfidence;

        // All caps typical for merchant names
        if (merchant.equals(merchant.toUpperCase())) {
            confidence += 0.05;
        }

        // Contains common merchant keywords
        String lowerMerchant = merchant.toLowerCase();
        if (lowerMerchant.contains("store") || lowerMerchant.contains("market")
                || lowerMerchant.contains("shop") || lowerMerchant.contains("restaurant")
                || lowerMerchant.contains("cafe")) {
            confidence += 0.05;
        }

        return Math.min(confidence, 1.0);
    }

    private TotalExtraction extractTotal(String text) {
        Matcher matcher = TOTAL_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                String amountStr = matcher.group(1).replace(",", "");
                BigDecimal amount = new BigDecimal(amountStr);

                // Confidence is higher if we found "total" explicitly
                double confidence = 0.85;
                if (matcher.group(0).toLowerCase().contains("total")) {
                    confidence = 0.95;
                }

                return new TotalExtraction(amount, confidence);
            } catch (NumberFormatException e) {
                log.warn("Failed to parse total amount: {}", matcher.group(1));
            }
        }

        // Try to find largest amount in text as fallback
        Pattern amountPattern = Pattern.compile("(\\d+\\.\\d{2})");
        Matcher amountMatcher = amountPattern.matcher(text);
        BigDecimal largestAmount = BigDecimal.ZERO;

        while (amountMatcher.find()) {
            try {
                BigDecimal amount = new BigDecimal(amountMatcher.group(1));
                if (amount.compareTo(largestAmount) > 0) {
                    largestAmount = amount;
                }
            } catch (NumberFormatException e) {
                // Skip invalid amounts
            }
        }

        if (largestAmount.compareTo(BigDecimal.ZERO) > 0) {
            return new TotalExtraction(largestAmount, 0.60); // Low confidence for fallback
        }

        return new TotalExtraction(null, 0.0);
    }

    private TaxExtraction extractTax(String text) {
        Matcher matcher = TAX_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                BigDecimal amount = new BigDecimal(matcher.group(1));
                return new TaxExtraction(amount, 0.90);
            } catch (NumberFormatException e) {
                log.warn("Failed to parse tax amount: {}", matcher.group(1));
            }
        }
        return new TaxExtraction(null, 0.0);
    }

    private DateExtraction extractDate(String text) {
        // Try multiple date patterns
        Pattern datePattern = Pattern.compile(
                "(?i)date[\\s:]*([0-9]{1,2}[/-][0-9]{1,2}[/-][0-9]{2,4})|([0-9]{4}-[0-9]{2}-[0-9]{2})|([A-Za-z]{3,9}\\s+[0-9]{1,2},\\s+[0-9]{4})");
        Matcher matcher = datePattern.matcher(text);

        if (matcher.find()) {
            String dateStr = matcher.group(1) != null ? matcher.group(1)
                    : matcher.group(2) != null ? matcher.group(2) : matcher.group(3);

            for (DateTimeFormatter formatter : DATE_FORMATTERS) {
                try {
                    LocalDate date = LocalDate.parse(dateStr, formatter);
                    return new DateExtraction(date, 0.85);
                } catch (DateTimeParseException e) {
                    // Try next formatter
                }
            }
        }

        return new DateExtraction(null, 0.0);
    }

    private List<ExtractionResult.LineItem> extractLineItems(String[] lines, String fullText) {
        List<ExtractionResult.LineItem> items = new ArrayList<>();

        // Pattern: Item description followed by price
        // e.g., "Milk 3.00" or "Eggs $4.00" or "Bread   2.50"
        Pattern lineItemPattern = Pattern.compile(
                "^([A-Za-z][A-Za-z\\s]+?)\\s+(?:\\$)?(\\d+\\.\\d{2})$");

        for (String line : lines) {
            String trimmed = line.trim();
            Matcher matcher = lineItemPattern.matcher(trimmed);

            if (matcher.find()) {
                String description = matcher.group(1).trim();
                BigDecimal price = new BigDecimal(matcher.group(2));

                // Skip if description contains keywords that aren't items
                String lowerDesc = description.toLowerCase();
                if (lowerDesc.contains("total") || lowerDesc.contains("tax")
                        || lowerDesc.contains("subtotal") || lowerDesc.contains("balance")) {
                    continue;
                }

                items.add(new ExtractionResult.LineItem(
                        description,
                        price, // Assume unit price = total price for simple items
                        1, // Default quantity
                        price,
                        0.75 // Moderate confidence for line items
                ));
            }
        }

        return items;
    }

    private double calculateLineItemsConfidence(List<ExtractionResult.LineItem> items) {
        if (items.isEmpty()) {
            return 0.0;
        }

        return items.stream()
                .mapToDouble(ExtractionResult.LineItem::getConfidence)
                .average()
                .orElse(0.0);
    }

    private static class TotalExtraction {
        final BigDecimal amount;
        final double confidence;

        TotalExtraction(BigDecimal amount, double confidence) {
            this.amount = amount;
            this.confidence = confidence;
        }
    }

    private static class TaxExtraction {
        final BigDecimal amount;
        final double confidence;

        TaxExtraction(BigDecimal amount, double confidence) {
            this.amount = amount;
            this.confidence = confidence;
        }
    }

    private static class DateExtraction {
        final LocalDate date;
        final double confidence;

        DateExtraction(LocalDate date, double confidence) {
            this.date = date;
            this.confidence = confidence;
        }
    }
}
