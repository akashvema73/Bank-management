package com.villagebank;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name = "fraud_alerts")
public class FraudAlert {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String accountNumber, status;
    public int riskScore;
    @Column(length = 500) public String reason;
    @Column(precision = 15, scale = 2) public BigDecimal amount;
    public LocalDateTime createdAt;
}
