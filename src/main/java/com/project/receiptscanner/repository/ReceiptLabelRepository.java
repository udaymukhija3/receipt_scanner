package com.project.receiptscanner.repository;

import com.project.receiptscanner.entity.ReceiptLabel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReceiptLabelRepository extends JpaRepository<ReceiptLabel, Long> {

    Optional<ReceiptLabel> findByReceiptId(Long receiptId);

    List<ReceiptLabel> findByVerifiedTrue();

    List<ReceiptLabel> findByVerifiedFalse();

    List<ReceiptLabel> findByNeedsReannotationTrue();

    @Query("SELECT r FROM ReceiptLabel r WHERE r.annotatorId = :annotatorId ORDER BY r.createdAt DESC")
    List<ReceiptLabel> findByAnnotatorId(String annotatorId);

    @Query("SELECT COUNT(r) FROM ReceiptLabel r WHERE r.verified = true")
    long countVerifiedLabels();

    @Query("SELECT COUNT(r) FROM ReceiptLabel r WHERE r.needsReannotation = true")
    long countNeedsReannotation();
}
