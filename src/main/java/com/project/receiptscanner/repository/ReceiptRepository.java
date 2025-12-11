package com.project.receiptscanner.repository;

import com.project.receiptscanner.entity.Receipt;
import com.project.receiptscanner.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    List<Receipt> findByUserId(Long userId);

    List<Receipt> findByUserOrderByCreatedAtDesc(User user);
}
