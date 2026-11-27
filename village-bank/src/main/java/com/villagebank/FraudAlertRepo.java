package com.villagebank;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface FraudAlertRepo extends JpaRepository<FraudAlert, Long> {
    List<FraudAlert> findTop100ByOrderByIdDesc();
    long countByStatus(String status);
}
