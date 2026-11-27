package com.villagebank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/staff")
public class StaffController {
    @Autowired BankService s;
    User st(User u) { if (!"ADMIN".equals(u.role) && !"EMPLOYEE".equals(u.role)) throw new ForbiddenException(); return u; }
    User ad(User u) { if (!"ADMIN".equals(u.role)) throw new ForbiddenException(); return u; }

    @GetMapping("/pending")
    public List<Map<String, Object>> pending(@RequestAttribute("user") User u) { st(u); return s.pendingAccounts(); }

    @PostMapping("/accounts/{id}/{action}")
    public Map<String, Object> accountAction(@RequestAttribute("user") User u, @PathVariable("id") Long id, @PathVariable("action") String action) {
        st(u);
        if (action.equals("block") || action.equals("unblock")) ad(u);
        Account a = s.accountAction(id, action, u.username);
        return Map.of("message", "Account " + a.accountNumber + " is now " + a.status);
    }

    @GetMapping("/customers")
    public List<Map<String, Object>> customers(@RequestAttribute("user") User u, @RequestParam(name = "q", defaultValue = "") String q) {
        st(u); return s.customers(q);
    }

    @PostMapping("/users/{id}/unlock")
    public Map<String, Object> unlock(@RequestAttribute("user") User u, @PathVariable("id") Long id) {
        ad(u); s.unlockUser(id, u.username);
        return Map.of("message", "User unlocked");
    }

    @PostMapping("/cash")
    public Map<String, Object> cash(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        st(u);
        String kind = BankService.s(b, "kind");
        String desc = BankService.s(b, "description");
        if (kind.equals("SCHEME")) desc = "Govt Scheme: " + desc;
        return s.cash(BankService.s(b, "accountNumber"), b.get("amount"), kind, desc, u.username);
    }

    @GetMapping("/statement/{no}")
    public List<Txn> statement(@RequestAttribute("user") User u, @PathVariable("no") String no) { st(u); return s.statement(no, 200); }

    @GetMapping("/loans/pending")
    public List<Map<String, Object>> pendingLoans(@RequestAttribute("user") User u) { ad(u); return s.pendingLoanView(); }

    @PostMapping("/loans/{id}/approve")
    public Map<String, Object> approve(@RequestAttribute("user") User u, @PathVariable("id") Long id, @RequestBody Map<String, Object> b) {
        ad(u); Loan l = s.approveLoan(id, b.get("rate"), u.username);
        return Map.of("message", "Loan approved. EMI/Total payable: " + l.emi);
    }

    @PostMapping("/loans/{id}/reject")
    public Map<String, Object> reject(@RequestAttribute("user") User u, @PathVariable("id") Long id) {
        ad(u); s.rejectLoan(id, u.username);
        return Map.of("message", "Loan rejected");
    }

    @GetMapping("/report")
    public Map<String, Object> report(@RequestAttribute("user") User u) { ad(u); return s.report(); }

    @GetMapping("/audit")
    public List<AuditLog> audit(@RequestAttribute("user") User u) { ad(u); return s.auditLog(); }

    @PostMapping("/employees")
    public Map<String, Object> employee(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        ad(u); s.createEmployee(b, u.username);
        return Map.of("message", "Employee created");
    }

    @GetMapping("/complaints")
    public List<Complaint> complaints(@RequestAttribute("user") User u) { st(u); return s.allComplaints(); }

    @PostMapping("/complaints/{id}/reply")
    public Map<String, Object> reply(@RequestAttribute("user") User u, @PathVariable("id") Long id, @RequestBody Map<String, Object> b) {
        st(u); s.replyComplaint(id, BankService.s(b, "reply"), u.username);
        return Map.of("message", "Reply sent");
    }

    @PostMapping("/interest/run")
    public Map<String, Object> runInterest(@RequestAttribute("user") User u) { ad(u); return s.creditInterestAll(u.username); }

    @GetMapping("/alerts")
    public List<FraudAlert> alerts(@RequestAttribute("user") User u) { ad(u); return s.alertList(); }

    @PostMapping("/alerts/{id}/review")
    public Map<String, Object> reviewAlert(@RequestAttribute("user") User u, @PathVariable("id") Long id) {
        ad(u); s.reviewAlert(id, u.username);
        return Map.of("message", "Alert marked as reviewed");
    }

    @PostMapping("/users/{id}/reset-password")
    public Map<String, Object> resetPassword(@RequestAttribute("user") User u, @PathVariable("id") Long id) {
        ad(u);
        String temp = s.resetPassword(id, u.username);
        return Map.of("message", "Password reset", "password", temp);
    }

    @GetMapping("/employees")
    public List<Map<String, Object>> employees(@RequestAttribute("user") User u) { ad(u); return s.employees(); }

    @GetMapping("/passbook/{no}/pdf")
    public ResponseEntity<byte[]> passbookPdf(@RequestAttribute("user") User u, @PathVariable("no") String no) {
        st(u);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=passbook-" + no + ".pdf")
                .contentType(MediaType.APPLICATION_PDF).body(s.passbookPdf(no));
    }
}
