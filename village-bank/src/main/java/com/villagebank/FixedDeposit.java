package com.villagebank;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
@Entity @Table(name = "fixed_deposits")
public class FixedDeposit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String accountNumber, status;
    @Column(precision = 15, scale = 2) public BigDecimal amount, maturityAmount;
    @Column(precision = 5, scale = 2) public BigDecimal rate;
    public int months;
    public LocalDate startDate, maturityDate;
}
