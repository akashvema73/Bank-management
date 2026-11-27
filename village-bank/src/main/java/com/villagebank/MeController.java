package com.villagebank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
/** Things every logged-in user can do (customer, employee, admin). */
@RestController
@RequestMapping("/api/me")
public class MeController {
    @Autowired BankService s;

    @PostMapping("/password")
    public Map<String, Object> changePassword(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        s.changePassword(u, BankService.s(b, "oldPassword"), BankService.s(b, "newPassword"));
        return Map.of("message", "Password changed");
    }

    @GetMapping("/rules")
    public Map<String, Object> rules() { return s.rules(); }
}
