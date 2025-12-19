package com.project.receiptscanner.repository;

import com.project.receiptscanner.entity.ExtractionError;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ExtractionErrorRepository extends JpaRepository<ExtractionError, Long> {

    List<ExtractionError> findByCreatedAtAfter(LocalDateTime since);

    List<ExtractionError> findByRequiresHumanReviewTrueAndResolvedFalse();

    List<ExtractionError> findByErrorCategory(ExtractionError.ErrorCategory category);

    @Query("SELECT e FROM ExtractionError e WHERE e.receipt.id = :receiptId ORDER BY e.createdAt DESC")
    List<ExtractionError> findByReceiptId(Long receiptId);

    @Query("SELECT e.errorType, COUNT(e) FROM ExtractionError e WHERE e.createdAt > :since GROUP BY e.errorType ORDER BY COUNT(e) DESC")
    List<Object[]> findTopErrorTypes(LocalDateTime since);
}
