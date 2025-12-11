package com.project.receiptscanner.service;

import com.project.receiptscanner.dto.ParsedReceipt;
import com.project.receiptscanner.entity.Receipt;
import com.project.receiptscanner.entity.ReceiptStatus;
import com.project.receiptscanner.repository.ReceiptRepository;
import com.project.receiptscanner.repository.ReceiptItemRepository;
import com.project.receiptscanner.service.parser.ParsingEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptProcessor {

    private static final Logger log = LoggerFactory.getLogger(ReceiptProcessor.class);

    private final ReceiptRepository receiptRepository;
    private final ReceiptItemRepository receiptItemRepository;
    private final ParsingEngine parsingEngine;
    private final AlertService alertService;

    public ReceiptProcessor(ReceiptRepository receiptRepository,
            ReceiptItemRepository receiptItemRepository,
            ParsingEngine parsingEngine,
            AlertService alertService) {
        this.receiptRepository = receiptRepository;
        this.receiptItemRepository = receiptItemRepository;
        this.parsingEngine = parsingEngine;
        this.alertService = alertService;
    }

    @Async
    @Transactional
    public void processAsync(Long receiptId) {
        log.info("Starting async processing for receipt ID: {}", receiptId);

        Receipt receipt = receiptRepository.findById(receiptId).orElseThrow();

        try {
            // 1. Simulate OCR Call (Wait 1 second)
            Thread.sleep(1000);

            // TODO: Integrate Google Vision API here
            String mockedOcrResult = "Walmart Supercenter\nDate 12/05/2024\nMilk 3.00\nEggs 4.00\nTotal: 25.00";

            // 2. Parse Data
            ParsedReceipt parsed = parsingEngine.parse(mockedOcrResult);

            // 3. Update DB
            receipt.setMerchantName(parsed.getMerchant());
            receipt.setTotalAmount(parsed.getTotal());
            receipt.setRawOcrText(mockedOcrResult);
            receipt.setStatus(ReceiptStatus.COMPLETED);

            // Persist items
            if (parsed.getItems() != null && !parsed.getItems().isEmpty()) {
                parsed.getItems().forEach(item -> item.setReceipt(receipt));
                receiptItemRepository.saveAll(parsed.getItems());
            }

            receiptRepository.save(receipt);
            log.info("Processing completed for receipt ID: {}", receiptId);

            // 4. Check Alerts
            try {
                alertService.checkAlerts(receipt.getUser(), parsed);
            } catch (Exception e) {
                log.error("Error checking alerts for receipt {}", receiptId, e);
            }

        } catch (Exception e) {
            log.error("Error processing receipt {}", receiptId, e);
            receipt.setStatus(ReceiptStatus.FAILED);
            receiptRepository.save(receipt);
        }
    }
}
