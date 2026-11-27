package com.villagebank;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name = "transactions")
public class Txn {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String accountNumber;
    @Column(name = "txn_type") public String type;
    @Column(precision = 15, scale = 2) public BigDecimal amount, balanceAfter;
    public String description;
    public LocalDateTime createdAt;
}
