package com.villagebank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Race condition test: balance 1000, two withdrawals (500 and 700) start at the same moment.
 * Correct result: exactly ONE succeeds, balance is 500 or 300, never negative.
 * Needs MySQL running. Run with:  mvn test
 */
@SpringBootTest
class ConcurrencyTest {
    @Autowired BankService svc;
    @Autowired AccountRepo accounts;
    @Autowired UserRepo users;
    @Autowired TxnRepo txns;

    @Test
    void twoWithdrawalsAtSameTimeNeverOverdraw() throws Exception {
        User u = new User();
        u.username = "race-" + System.nanoTime(); u.role = "CUSTOMER"; u.fullName = "Race Test"; u.passwordHash = "x";
        users.save(u);
        Account a = new Account();
        a.accountNumber = "T" + System.nanoTime(); a.userId = u.id; a.accountType = "JANDHAN";   // no minimum balance, so the 500 + 700 race is a fair test
        a.status = "ACTIVE"; a.balance = new BigDecimal("1000.00"); a.createdAt = LocalDateTime.now();
        accounts.save(a);
        final String no = a.accountNumber;
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger ok = new AtomicInteger();
            Callable<Void> w500 = () -> { start.await(); try { svc.cash(no, "500", "WITHDRAW", "race test", "test"); ok.incrementAndGet(); } catch (IllegalArgumentException e) { } return null; };
            Callable<Void> w700 = () -> { start.await(); try { svc.cash(no, "700", "WITHDRAW", "race test", "test"); ok.incrementAndGet(); } catch (IllegalArgumentException e) { } return null; };
            Future<Void> f1 = pool.submit(w500);
            Future<Void> f2 = pool.submit(w700);
            start.countDown();
            f1.get(); f2.get();
            BigDecimal bal = accounts.findByAccountNumber(no).get().balance;
            assertEquals(1, ok.get(), "exactly one withdrawal must succeed");
            assertTrue(bal.compareTo(new BigDecimal("500.00")) == 0 || bal.compareTo(new BigDecimal("300.00")) == 0, "balance was " + bal);
        } finally {
            pool.shutdown();
            txns.deleteAll(txns.findByAccountNumberOrderByIdDesc(no, PageRequest.of(0, 100)));
            accounts.delete(accounts.findByAccountNumber(no).get());
            users.delete(users.findById(u.id).get());
        }
    }
}
