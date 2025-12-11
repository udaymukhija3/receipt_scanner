package com.project.receiptscanner.service;

import com.project.receiptscanner.entity.Alert;
import com.project.receiptscanner.entity.User;
import com.project.receiptscanner.dto.ParsedReceipt;
import com.project.receiptscanner.repository.AlertRepository;
import com.project.receiptscanner.repository.ReceiptItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final AlertRepository alertRepository;
    private final ReceiptItemRepository receiptItemRepository;

    public AlertService(AlertRepository alertRepository, ReceiptItemRepository receiptItemRepository) {
        this.alertRepository = alertRepository;
        this.receiptItemRepository = receiptItemRepository;
    }

    public void checkAlerts(User user, ParsedReceipt parsedReceipt) {
        log.info("Checking alerts for user: {}", user.getEmail());

        // 1. Get Active Alerts
        List<Alert> alerts = alertRepository.findByUserIdAndIsActiveTrue(user.getId());
        if (alerts.isEmpty())
            return;

        // 2. Calculate Spending (Simplified: Just re-calculate monthly total for
        // relevant categories)
        LocalDate startOfMonth = LocalDate.now().withDayOfMonth(1);

        // Get all spending for this user this month
        List<ReceiptItemRepository.CategorySpend> spendReport = receiptItemRepository
                .findSpendingByCategory(user.getId(), startOfMonth);

        Map<String, Double> spendMap = spendReport.stream()
                .collect(Collectors.toMap(
                        ReceiptItemRepository.CategorySpend::getCategoryName,
                        ReceiptItemRepository.CategorySpend::getTotalSpend));

        // 3. Verify Constraints
        for (Alert alert : alerts) {
            if (alert.getCategory() == null)
                continue;

            String categoryName = alert.getCategory().getName();
            Double currentSpend = spendMap.getOrDefault(categoryName, 0.0);

            if (currentSpend > alert.getThresholdAmount().doubleValue()) {
                triggerAlert(user, alert, currentSpend);
            }
        }
    }

    private void triggerAlert(User user, Alert alert, Double currentSpend) {
        log.warn("ALERT TRIGGERED for User {}: Category {} is at ${}, exceeding threshold of ${}",
                user.getId(),
                alert.getCategory().getName(),
                currentSpend,
                alert.getThresholdAmount());

        // TODO: Create Notification record in DB
    }
}
