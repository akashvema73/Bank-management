package com.villagebank;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface FdRepo extends JpaRepository<FixedDeposit, Long> {
    List<FixedDeposit> findByAccountNumberOrderByIdDesc(String n);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FixedDeposit f where f.id = :id")
    Optional<FixedDeposit> lockById(@Param("id") Long id);
}
