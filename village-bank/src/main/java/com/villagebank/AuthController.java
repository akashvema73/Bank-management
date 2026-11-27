package com.villagebank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @Autowired BankService svc;
    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody Map<String, Object> b) { return svc.register(b); }
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> b) {
        return svc.login(String.valueOf(b.get("username")).trim(), String.valueOf(b.get("password")));
    }
}
