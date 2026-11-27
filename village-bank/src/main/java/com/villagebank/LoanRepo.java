package com.villagebank;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface LoanRepo extends JpaRepository<Loan, Long> {
    List<Loan> findByAccountNumberOrderByIdDesc(String n);
    List<Loan> findByStatus(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> lockById(@Param("id") Long id);

    @Query("select l.accountNumber from Loan l where l.id = :id")
    Optional<String> accountNumberOf(@Param("id") Long id);
}
