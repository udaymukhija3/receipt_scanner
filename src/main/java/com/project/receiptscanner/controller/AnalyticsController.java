package com.project.receiptscanner.controller;

import com.project.receiptscanner.repository.ReceiptItemRepository.CategorySpend;
import com.project.receiptscanner.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/spending-by-category")
    public ResponseEntity<List<CategorySpend>> getSpendingByCategory(@RequestParam("userId") Long userId) {
        // In real app, user ID comes from security context
        return ResponseEntity.ok(analyticsService.getSpendingByCategory(userId));
    }
}
