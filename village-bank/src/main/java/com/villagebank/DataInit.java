package com.villagebank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
@Component
public class DataInit implements CommandLineRunner {
    @Autowired UserRepo users;
    @Override
    public void run(String... args) {
        make("admin", "admin123", "ADMIN", "Bank Manager");
        make("employee", "emp123", "EMPLOYEE", "Bank Mitra / Cashier");
    }
    void make(String un, String pw, String role, String name) {
        if (users.findByUsername(un).isPresent()) return;
        User u = new User();
        u.username = un; u.role = role; u.fullName = name;
        u.passwordHash = new BCryptPasswordEncoder().encode(pw);
        users.save(u);
    }
}
