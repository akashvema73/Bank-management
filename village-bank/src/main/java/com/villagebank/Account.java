package com.villagebank;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name = "accounts")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true) public String accountNumber;
    public Long userId;
    public String accountType, shgName, status;
    @Column(precision = 15, scale = 2) public BigDecimal balance = BigDecimal.ZERO;
    public LocalDateTime createdAt;
    public String lastInterestMonth;
}
