package com.project.receiptscanner.service.parser;

import com.project.receiptscanner.dto.ParsedReceipt;
import com.project.receiptscanner.entity.ReceiptItem;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ParsingEngine {

    // Simple regex for format "Total ... 25.00" or similar
    private static final Pattern TOTAL_PATTERN = Pattern.compile("(?i)total[\\s:$]*(\\d+\\.\\d{2})");

    public ParsedReceipt parse(String rawText) {
        // 1. Extract Merchant (Assume first line for MVP)
        String[] lines = rawText.split("\\n");
        String merchant = lines.length > 0 ? lines[0].trim() : "Unknown";

        // 2. Extract Total
        BigDecimal total = extractTotal(rawText);

        // 3. Extract Items (TODO: Implement granular line item parsing)

        return ParsedReceipt.builder()
                .merchant(merchant)
                .total(total)
                .items(new ArrayList<>())
                .build();
    }

    private BigDecimal extractTotal(String text) {
        Matcher matcher = TOTAL_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                return new BigDecimal(matcher.group(1));
            } catch (NumberFormatException e) {
                return BigDecimal.ZERO;
            }
        }
        return BigDecimal.ZERO;
    }
}
