package com.project.receiptscanner.entity;

public enum ReceiptStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED,
    NEEDS_REVIEW  // Low confidence extraction requiring manual verification
}
