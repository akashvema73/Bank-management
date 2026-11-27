package com.villagebank;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name = "loans")
public class Loan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String accountNumber, loanType, purpose, cropSeason, status;
    @Column(precision = 15, scale = 2) public BigDecimal amount, emi, outstanding;
    @Column(precision = 5, scale = 2) public BigDecimal rate;
    public int months;
    @Column(precision = 8, scale = 2) public BigDecimal acres;
    public String crop;
    public LocalDateTime createdAt;
}
