package com.project.receiptscanner.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "receipt_items")
public class ReceiptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", nullable = false)
    private Receipt receipt;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "raw_description")
    private String rawDescription;

    @Column(name = "normalized_name")
    private String normalizedName;

    private Integer quantity;

    @Column(name = "unit_price")
    private BigDecimal unitPrice;

    @Column(name = "total_price")
    private BigDecimal totalPrice;

    public ReceiptItem() {
    }

    public ReceiptItem(Long id, Receipt receipt, Category category, String rawDescription,
            String normalizedName, Integer quantity, BigDecimal unitPrice, BigDecimal totalPrice) {
        this.id = id;
        this.receipt = receipt;
        this.category = category;
        this.rawDescription = rawDescription;
        this.normalizedName = normalizedName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = totalPrice;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Receipt getReceipt() {
        return receipt;
    }

    public void setReceipt(Receipt receipt) {
        this.receipt = receipt;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getRawDescription() {
        return rawDescription;
    }

    public void setRawDescription(String rawDescription) {
        this.rawDescription = rawDescription;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public void setNormalizedName(String normalizedName) {
        this.normalizedName = normalizedName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public static ReceiptItemBuilder builder() {
        return new ReceiptItemBuilder();
    }

    public static class ReceiptItemBuilder {
        private Long id;
        private Receipt receipt;
        private Category category;
        private String rawDescription;
        private String normalizedName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;

        public ReceiptItemBuilder id(Long id) {
            this.id = id;
            return this;
        }

        public ReceiptItemBuilder receipt(Receipt receipt) {
            this.receipt = receipt;
            return this;
        }

        public ReceiptItemBuilder category(Category category) {
            this.category = category;
            return this;
        }

        public ReceiptItemBuilder rawDescription(String rawDescription) {
            this.rawDescription = rawDescription;
            return this;
        }

        public ReceiptItemBuilder normalizedName(String normalizedName) {
            this.normalizedName = normalizedName;
            return this;
        }

        public ReceiptItemBuilder quantity(Integer quantity) {
            this.quantity = quantity;
            return this;
        }

        public ReceiptItemBuilder unitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
            return this;
        }

        public ReceiptItemBuilder totalPrice(BigDecimal totalPrice) {
            this.totalPrice = totalPrice;
            return this;
        }

        public ReceiptItem build() {
            return new ReceiptItem(id, receipt, category, rawDescription, normalizedName, quantity, unitPrice,
                    totalPrice);
        }
    }
}
