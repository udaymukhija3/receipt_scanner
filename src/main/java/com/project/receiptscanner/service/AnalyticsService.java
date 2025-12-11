package com.project.receiptscanner.service;

import com.project.receiptscanner.repository.ReceiptItemRepository;
import com.project.receiptscanner.repository.ReceiptItemRepository.CategorySpend;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class AnalyticsService {

    private final ReceiptItemRepository receiptItemRepository;

    public AnalyticsService(ReceiptItemRepository receiptItemRepository) {
        this.receiptItemRepository = receiptItemRepository;
    }

    /**
     * Get total spending grouped by category for the current month (or specified
     * range).
     */
    public List<CategorySpend> getSpendingByCategory(Long userId) {
        // Default to first day of current month
        LocalDate startOfMonth = LocalDate.now().withDayOfMonth(1);
        return receiptItemRepository.findSpendingByCategory(userId, startOfMonth);
    }

    // Future: Add year-over-year inflation analysis here
}
