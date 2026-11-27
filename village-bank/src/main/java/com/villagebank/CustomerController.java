package com.villagebank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/customer")
public class CustomerController {
    @Autowired BankService s;
    @Autowired UserRepo users;
    User c(User u) { if (!"CUSTOMER".equals(u.role)) throw new ForbiddenException(); return u; }

    @GetMapping("/account")
    public Account account(@RequestAttribute("user") User u) { return s.accountOf(c(u)); }

    @GetMapping("/statement")
    public List<Txn> statement(@RequestAttribute("user") User u, @RequestParam(name = "limit", defaultValue = "50") int limit) {
        return s.statement(s.accountOf(c(u)).accountNumber, limit);
    }

    @PostMapping("/transfer")
    public Map<String, Object> transfer(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        s.transfer(c(u), BankService.s(b, "to"), b.get("amount"), BankService.s(b, "remark"));
        return Map.of("message", "Transfer successful");
    }

    @GetMapping("/loans")
    public List<Loan> loans(@RequestAttribute("user") User u) { return s.loansOf(s.accountOf(c(u)).accountNumber); }

    @PostMapping("/loans")
    public Map<String, Object> apply(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        Loan l = s.applyLoan(c(u), b);
        return Map.of("message", "Loan application #" + l.id + " submitted for approval");
    }

    @PostMapping("/loans/{id}/repay")
    public Map<String, Object> repay(@RequestAttribute("user") User u, @PathVariable("id") Long id, @RequestBody Map<String, Object> b) {
        Loan l = s.repay(c(u), id, b.get("amount"));
        return Map.of("message", "Payment done. Outstanding: " + l.outstanding);
    }

    @GetMapping("/fds")
    public List<FixedDeposit> fds(@RequestAttribute("user") User u) { return s.fdsOf(s.accountOf(c(u)).accountNumber); }

    @PostMapping("/fds")
    public Map<String, Object> openFd(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        int months;
        try { months = Integer.parseInt(BankService.s(b, "months")); } catch (Exception e) { throw new IllegalArgumentException("Invalid months"); }
        FixedDeposit f = s.openFd(c(u), b.get("amount"), months);
        return Map.of("message", "FD opened. Maturity amount: " + f.maturityAmount);
    }

    @PostMapping("/fds/{id}/close")
    public Map<String, Object> closeFd(@RequestAttribute("user") User u, @PathVariable("id") Long id) { return s.closeFd(c(u), id); }

    @GetMapping("/complaints")
    public List<Complaint> complaints(@RequestAttribute("user") User u) { return s.complaintsOf(c(u).id); }

    @PostMapping("/complaints")
    public Map<String, Object> addComplaint(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        s.addComplaint(c(u), BankService.s(b, "message"));
        return Map.of("message", "Complaint submitted");
    }

    @GetMapping("/profile")
    public User profile(@RequestAttribute("user") User u) { return c(u); }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@RequestAttribute("user") User u, @RequestBody Map<String, Object> b) {
        c(u);
        u.address = BankService.s(b, "address");
        u.nominee = BankService.s(b, "nominee");
        users.save(u);
        return Map.of("message", "Profile updated");
    }

    @GetMapping("/kcc-crops")
    public Map<String, Integer> kccCrops(@RequestAttribute("user") User u) { c(u); return s.kccCrops(); }

    @GetMapping("/kcc-limit")
    public Map<String, Object> kccLimit(@RequestAttribute("user") User u, @RequestParam(name = "crop", defaultValue = "") String crop,
            @RequestParam(name = "acres", defaultValue = "") String acres, @RequestParam(name = "months", defaultValue = "12") String months) {
        c(u); return s.kccLimitInfo(crop, acres, months);
    }

    @GetMapping("/loan-preview")
    public Map<String, Object> loanPreview(@RequestAttribute("user") User u, @RequestParam(name = "type", defaultValue = "") String type,
            @RequestParam(name = "amount", defaultValue = "") String amount, @RequestParam(name = "months", defaultValue = "") String months,
            @RequestParam(name = "rate", defaultValue = "") String rate) {
        c(u); return s.loanPreview(type, amount, months, rate);
    }

    @GetMapping("/passbook/pdf")
    public ResponseEntity<byte[]> passbookPdf(@RequestAttribute("user") User u) {
        String no = s.accountOf(c(u)).accountNumber;
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=passbook-" + no + ".pdf")
                .contentType(MediaType.APPLICATION_PDF).body(s.passbookPdf(no));
    }
}
