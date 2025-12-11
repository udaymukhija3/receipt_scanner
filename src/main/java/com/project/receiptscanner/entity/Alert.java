package com.project.receiptscanner.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "threshold_amount", nullable = false)
    private BigDecimal thresholdAmount;

    @Column(name = "period_type")
    private String periodType = "MONTHLY"; // WEEKLY, MONTHLY

    @Column(name = "is_active")
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public Alert() {
    }

    public Alert(Integer id, User user, Category category, BigDecimal thresholdAmount, String periodType,
            Boolean isActive, LocalDateTime createdAt) {
        this.id = id;
        this.user = user;
        this.category = category;
        this.thresholdAmount = thresholdAmount;
        this.periodType = periodType;
        this.isActive = isActive;
        this.createdAt = createdAt;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public BigDecimal getThresholdAmount() {
        return thresholdAmount;
    }

    public void setThresholdAmount(BigDecimal thresholdAmount) {
        this.thresholdAmount = thresholdAmount;
    }

    public String getPeriodType() {
        return periodType;
    }

    public void setPeriodType(String periodType) {
        this.periodType = periodType;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public static AlertBuilder builder() {
        return new AlertBuilder();
    }

    public static class AlertBuilder {
        private Integer id;
        private User user;
        private Category category;
        private BigDecimal thresholdAmount;
        private String periodType = "MONTHLY";
        private Boolean isActive = true;
        private LocalDateTime createdAt;

        public AlertBuilder id(Integer id) {
            this.id = id;
            return this;
        }

        public AlertBuilder user(User user) {
            this.user = user;
            return this;
        }

        public AlertBuilder category(Category category) {
            this.category = category;
            return this;
        }

        public AlertBuilder thresholdAmount(BigDecimal thresholdAmount) {
            this.thresholdAmount = thresholdAmount;
            return this;
        }

        public AlertBuilder periodType(String periodType) {
            this.periodType = periodType;
            return this;
        }

        public AlertBuilder isActive(Boolean isActive) {
            this.isActive = isActive;
            return this;
        }

        public AlertBuilder createdAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Alert build() {
            return new Alert(id, user, category, thresholdAmount, periodType, isActive, createdAt);
        }
    }
}
