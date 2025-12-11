package com.project.receiptscanner.dto;

import com.project.receiptscanner.entity.ReceiptItem;
import java.math.BigDecimal;
import java.util.List;

public class ParsedReceipt {
    private String merchant;
    private BigDecimal total;
    private List<ReceiptItem> items;

    public ParsedReceipt() {
    }

    public ParsedReceipt(String merchant, BigDecimal total, List<ReceiptItem> items) {
        this.merchant = merchant;
        this.total = total;
        this.items = items;
    }

    public String getMerchant() {
        return merchant;
    }

    public void setMerchant(String merchant) {
        this.merchant = merchant;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public List<ReceiptItem> getItems() {
        return items;
    }

    public void setItems(List<ReceiptItem> items) {
        this.items = items;
    }

    public static ParsedReceiptBuilder builder() {
        return new ParsedReceiptBuilder();
    }

    public static class ParsedReceiptBuilder {
        private String merchant;
        private BigDecimal total;
        private List<ReceiptItem> items;

        public ParsedReceiptBuilder merchant(String merchant) {
            this.merchant = merchant;
            return this;
        }

        public ParsedReceiptBuilder total(BigDecimal total) {
            this.total = total;
            return this;
        }

        public ParsedReceiptBuilder items(List<ReceiptItem> items) {
            this.items = items;
            return this;
        }

        public ParsedReceipt build() {
            return new ParsedReceipt(merchant, total, items);
        }
    }
}
