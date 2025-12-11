package com.project.receiptscanner.repository;

import com.project.receiptscanner.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Integer> {
    List<Alert> findByUserIdAndIsActiveTrue(Long userId);
}
