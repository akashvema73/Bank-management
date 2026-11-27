package com.villagebank;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface AccountRepo extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountNumber(String n);
    Optional<Account> findFirstByUserId(Long userId);
    List<Account> findByStatus(String status);

    /** SELECT ... FOR UPDATE : other requests for this account wait until this transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.accountNumber = :no")
    Optional<Account> lockByAccountNumber(@Param("no") String no);

    @Query("select a.id from Account a where a.status = 'ACTIVE' order by a.id")
    List<Long> activeIds();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> lockById(@Param("id") Long id);

    /** Only the number is read (entity is NOT loaded), so the later lock reads fresh data. */
    @Query("select a.accountNumber from Account a where a.userId = :uid order by a.id")
    List<String> numbersByUserId(@Param("uid") Long uid);
}
