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
@Table(name = "receipt_labels")
public class ReceiptLabel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", nullable = false, unique = true)
    private Receipt receipt;

    @Column(name = "labeled_merchant_name")
    private String labeledMerchantName;

    @Column(name = "labeled_total_amount")
    private BigDecimal labeledTotalAmount;

    @Column(name = "labeled_purchase_date")
    private LocalDate labeledPurchaseDate;

    @Column(name = "labeled_tax_amount")
    private BigDecimal labeledTaxAmount;

    @Column(name = "annotator_id")
    private String annotatorId;

    @Column(name = "annotation_time_seconds")
    private Integer annotationTimeSeconds;

    @Column(name = "verified")
    private Boolean verified = false;

    @Column(name = "verification_by")
    private String verificationBy;

    @Column(name = "verification_at")
    private LocalDateTime verificationAt;

    @Column(name = "label_quality_score")
    private BigDecimal labelQualityScore;

    @Column(name = "needs_reannotation")
    private Boolean needsReannotation = false;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "receiptLabel", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReceiptLineItemLabel> lineItemLabels = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Constructors
    public ReceiptLabel() {
    }

    // Getters and Setters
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

    public String getLabeledMerchantName() {
        return labeledMerchantName;
    }

    public void setLabeledMerchantName(String labeledMerchantName) {
        this.labeledMerchantName = labeledMerchantName;
    }

    public BigDecimal getLabeledTotalAmount() {
        return labeledTotalAmount;
    }

    public void setLabeledTotalAmount(BigDecimal labeledTotalAmount) {
        this.labeledTotalAmount = labeledTotalAmount;
    }

    public LocalDate getLabeledPurchaseDate() {
        return labeledPurchaseDate;
    }

    public void setLabeledPurchaseDate(LocalDate labeledPurchaseDate) {
        this.labeledPurchaseDate = labeledPurchaseDate;
    }

    public BigDecimal getLabeledTaxAmount() {
        return labeledTaxAmount;
    }

    public void setLabeledTaxAmount(BigDecimal labeledTaxAmount) {
        this.labeledTaxAmount = labeledTaxAmount;
    }

    public String getAnnotatorId() {
        return annotatorId;
    }

    public void setAnnotatorId(String annotatorId) {
        this.annotatorId = annotatorId;
    }

    public Integer getAnnotationTimeSeconds() {
        return annotationTimeSeconds;
    }

    public void setAnnotationTimeSeconds(Integer annotationTimeSeconds) {
        this.annotationTimeSeconds = annotationTimeSeconds;
    }

    public Boolean getVerified() {
        return verified;
    }

    public void setVerified(Boolean verified) {
        this.verified = verified;
    }

    public String getVerificationBy() {
        return verificationBy;
    }

    public void setVerificationBy(String verificationBy) {
        this.verificationBy = verificationBy;
    }

    public LocalDateTime getVerificationAt() {
        return verificationAt;
    }

    public void setVerificationAt(LocalDateTime verificationAt) {
        this.verificationAt = verificationAt;
    }

    public BigDecimal getLabelQualityScore() {
        return labelQualityScore;
    }

    public void setLabelQualityScore(BigDecimal labelQualityScore) {
        this.labelQualityScore = labelQualityScore;
    }

    public Boolean getNeedsReannotation() {
        return needsReannotation;
    }

    public void setNeedsReannotation(Boolean needsReannotation) {
        this.needsReannotation = needsReannotation;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<ReceiptLineItemLabel> getLineItemLabels() {
        return lineItemLabels;
    }

    public void setLineItemLabels(List<ReceiptLineItemLabel> lineItemLabels) {
        this.lineItemLabels = lineItemLabels;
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
}
