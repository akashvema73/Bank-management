package com.villagebank;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
public interface TxnRepo extends JpaRepository<Txn, Long> {
    List<Txn> findByAccountNumberOrderByIdDesc(String n, Pageable p);
    long countByAccountNumber(String n);

    @Query("select sum(t.amount) from Txn t where t.accountNumber = :no and t.type in :types and t.createdAt >= :since")
    BigDecimal sumSince(@Param("no") String no, @Param("types") Collection<String> types, @Param("since") LocalDateTime since);

    @Query("select count(t) from Txn t where t.accountNumber = :no and t.type in :types and t.createdAt >= :since")
    long countSince(@Param("no") String no, @Param("types") Collection<String> types, @Param("since") LocalDateTime since);
}
