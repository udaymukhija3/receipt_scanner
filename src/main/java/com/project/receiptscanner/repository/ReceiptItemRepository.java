package com.project.receiptscanner.repository;

import com.project.receiptscanner.entity.ReceiptItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ReceiptItemRepository extends JpaRepository<ReceiptItem, Long> {

    // Aggregation DTO interface
    interface CategorySpend {
        String getCategoryName();

        Double getTotalSpend();
    }

    @Query("SELECT c.name as categoryName, SUM(ri.totalPrice) as totalSpend " +
            "FROM ReceiptItem ri " +
            "JOIN ri.category c " +
            "JOIN ri.receipt r " +
            "WHERE r.user.id = :userId " +
            "AND r.purchaseDate >= :startDate " +
            "GROUP BY c.name " +
            "ORDER BY totalSpend DESC")
    List<CategorySpend> findSpendingByCategory(@Param("userId") Long userId, @Param("startDate") LocalDate startDate);

    @Query("SELECT ri FROM ReceiptItem ri " +
            "JOIN FETCH ri.receipt r " +
            "WHERE r.user.id = :userId " +
            "AND LOWER(ri.normalizedName) LIKE LOWER(CONCAT('%', :itemName, '%')) " +
            "ORDER BY r.purchaseDate ASC")
    List<ReceiptItem> findItemHistory(@Param("userId") Long userId, @Param("itemName") String itemName);

}
