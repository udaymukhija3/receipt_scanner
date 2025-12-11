package com.project.receiptscanner.controller;

import com.project.receiptscanner.entity.Receipt;
import com.project.receiptscanner.entity.ReceiptStatus;
import com.project.receiptscanner.entity.User;
import com.project.receiptscanner.repository.ReceiptRepository;
import com.project.receiptscanner.repository.UserRepository;
import com.project.receiptscanner.service.FileStorageService;
import com.project.receiptscanner.service.ReceiptProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final FileStorageService fileStorageService;
    private final ReceiptRepository receiptRepository;
    private final UserRepository userRepository;
    private final ReceiptProcessor receiptProcessor;

    public ReceiptController(FileStorageService fileStorageService,
            ReceiptRepository receiptRepository,
            UserRepository userRepository,
            ReceiptProcessor receiptProcessor) {
        this.fileStorageService = fileStorageService;
        this.receiptRepository = receiptRepository;
        this.userRepository = userRepository;
        this.receiptProcessor = receiptProcessor;
    }

    @PostMapping("/upload")
    public ResponseEntity<Receipt> uploadReceipt(@RequestParam("file") MultipartFile file,
            @RequestParam("userId") Long userId) {
        try {
            // Find user (In real app, use @AuthenticationPrincipal)
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // 1. Upload to S3/MinIO
            String s3Key = fileStorageService.uploadFile(file, String.valueOf(userId));

            // 2. Create DB Record
            Receipt receipt = Receipt.builder()
                    .user(user)
                    .imageUrl(s3Key)
                    .status(ReceiptStatus.PENDING)
                    .build();

            Receipt savedReceipt = receiptRepository.save(receipt);

            // 3. Trigger Async Processing
            receiptProcessor.processAsync(savedReceipt.getId());

            // 4. Return result
            return ResponseEntity.ok(savedReceipt);

        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping
    public ResponseEntity<java.util.List<Receipt>> getReceipts(@RequestParam Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        java.util.List<Receipt> receipts = receiptRepository.findByUserOrderByCreatedAtDesc(user);
        return ResponseEntity.ok(receipts);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Receipt> getReceipt(@PathVariable Long id) {
        return receiptRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
