package com.project.receiptscanner.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "receipts")
public class Receipt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "image_url", nullable = false)
    private String imageUrl;

    @Column(name = "merchant_name")
    private String merchantName;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "total_amount")
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReceiptStatus status;

    @Column(name = "raw_ocr_text", columnDefinition = "TEXT")
    private String rawOcrText;

    @OneToMany(mappedBy = "receipt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReceiptItem> items = new ArrayList<>();

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public Receipt() {
    }

    public Receipt(Long id, User user, String imageUrl, String merchantName, LocalDate purchaseDate,
            BigDecimal totalAmount, ReceiptStatus status, String rawOcrText,
            List<ReceiptItem> items, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.user = user;
        this.imageUrl = imageUrl;
        this.merchantName = merchantName;
        this.purchaseDate = purchaseDate;
        this.totalAmount = totalAmount;
        this.status = status;
        this.rawOcrText = rawOcrText;
        this.items = items != null ? items : new ArrayList<>();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getMerchantName() {
        return merchantName;
    }

    public void setMerchantName(String merchantName) {
        this.merchantName = merchantName;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public void setPurchaseDate(LocalDate purchaseDate) {
        this.purchaseDate = purchaseDate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public ReceiptStatus getStatus() {
        return status;
    }

    public void setStatus(ReceiptStatus status) {
        this.status = status;
    }

    public String getRawOcrText() {
        return rawOcrText;
    }

    public void setRawOcrText(String rawOcrText) {
        this.rawOcrText = rawOcrText;
    }

    public List<ReceiptItem> getItems() {
        return items;
    }

    public void setItems(List<ReceiptItem> items) {
        this.items = items;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public static ReceiptBuilder builder() {
        return new ReceiptBuilder();
    }

    public static class ReceiptBuilder {
        private Long id;
        private User user;
        private String imageUrl;
        private String merchantName;
        private LocalDate purchaseDate;
        private BigDecimal totalAmount;
        private ReceiptStatus status;
        private String rawOcrText;
        private List<ReceiptItem> items;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public ReceiptBuilder id(Long id) {
            this.id = id;
            return this;
        }

        public ReceiptBuilder user(User user) {
            this.user = user;
            return this;
        }

        public ReceiptBuilder imageUrl(String imageUrl) {
            this.imageUrl = imageUrl;
            return this;
        }

        public ReceiptBuilder merchantName(String merchantName) {
            this.merchantName = merchantName;
            return this;
        }

        public ReceiptBuilder purchaseDate(LocalDate purchaseDate) {
            this.purchaseDate = purchaseDate;
            return this;
        }

        public ReceiptBuilder totalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public ReceiptBuilder status(ReceiptStatus status) {
            this.status = status;
            return this;
        }

        public ReceiptBuilder rawOcrText(String rawOcrText) {
            this.rawOcrText = rawOcrText;
            return this;
        }

        public ReceiptBuilder items(List<ReceiptItem> items) {
            this.items = items;
            return this;
        }

        public ReceiptBuilder createdAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public ReceiptBuilder updatedAt(LocalDateTime updatedAt) {
            this.updatedAt = updatedAt;
            return this;
        }

        public Receipt build() {
            return new Receipt(id, user, imageUrl, merchantName, purchaseDate, totalAmount, status, rawOcrText, items,
                    createdAt, updatedAt);
        }
    }
}
