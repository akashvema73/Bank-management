package com.villagebank;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name = "complaints")
public class Complaint {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long userId;
    public String username, status;
    @Column(length = 1000) public String message, reply;
    public LocalDateTime createdAt;
}
