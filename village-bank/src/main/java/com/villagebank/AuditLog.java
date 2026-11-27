package com.villagebank;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name = "audit_logs")
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String username;
    @Column(length = 500) public String action;
    public LocalDateTime createdAt;
}
