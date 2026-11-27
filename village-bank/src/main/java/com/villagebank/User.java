package com.villagebank;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, nullable = false) public String username;
    @JsonIgnore public String passwordHash;
    public String role, fullName, mobile, aadhaar, address, nominee;
    public int failedAttempts;
    public boolean locked;
}
