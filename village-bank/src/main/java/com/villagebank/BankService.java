package com.villagebank;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.security.SecureRandom;
import java.util.*;

@Service
public class BankService {
    @Autowired UserRepo users;
    @Autowired AccountRepo accounts;
    @Autowired TxnRepo txns;
    @Autowired LoanRepo loans;
    @Autowired FdRepo fds;
    @Autowired ComplaintRepo complaints;
    @Autowired AuditRepo audits;
    @Autowired FraudAlertRepo alerts;
    @Autowired PlatformTransactionManager txm;
    @Autowired PdfService pdf;
    @Value("${bank.savings-interest-rate:4.0}") double interestRate;
    @Value("${bank.min-balance-savings:500}") BigDecimal minBalance;
    @Value("${bank.daily-limit:50000}") BigDecimal dailyLimit;
    @Value("${bank.fraud-large-amount:25000}") BigDecimal fraudLarge;
    BCryptPasswordEncoder enc = new BCryptPasswordEncoder();

    // ---------- helpers ----------
    static BigDecimal bd(double d) { return BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP); }
    static IllegalArgumentException bad(String m) { return new IllegalArgumentException(m); }
    static String s(Map<String, Object> m, String k) { Object o = m.get(k); return o == null ? "" : o.toString().trim(); }
    static BigDecimal amt(Object o) {
        BigDecimal b;
        try { b = new BigDecimal(String.valueOf(o).trim()).setScale(2, RoundingMode.HALF_UP); }
        catch (Exception e) { throw bad("Invalid amount"); }
        if (b.signum() <= 0) throw bad("Amount must be greater than zero");
        if (b.compareTo(new BigDecimal("10000000")) > 0) throw bad("Amount too large");
        return b;
    }
    public void audit(String who, String what) {
        AuditLog a = new AuditLog();
        a.username = who; a.action = what; a.createdAt = LocalDateTime.now();
        audits.save(a);
    }
    public Account accountOf(User u) {
        return accounts.findFirstByUserId(u.id).orElseThrow(() -> bad("No account found"));
    }
    /** Account number of the logged-in customer (reads only the number, no entity is loaded). */
    String accNo(User u) {
        List<String> l = accounts.numbersByUserId(u.id);
        if (l.isEmpty()) throw bad("No account found");
        return l.get(0);
    }
    /** Locks the account row until the current transaction ends (prevents race conditions). */
    Account active(String no) {
        Account a = accounts.lockByAccountNumber(no).orElseThrow(() -> bad("Account not found: " + no));  // row lock
        if (!"ACTIVE".equals(a.status)) throw bad("Account " + no + " is not active (" + a.status + ")");
        return a;
    }
    void record(Account a, String type, BigDecimal amount, String desc) {
        Txn t = new Txn();
        t.accountNumber = a.accountNumber; t.type = type; t.amount = amount;
        t.balanceAfter = a.balance; t.description = desc; t.createdAt = LocalDateTime.now();
        txns.save(t);
    }

    // ---------- auth ----------
    @Transactional
    public Map<String, Object> register(Map<String, Object> m) {
        String name = s(m, "fullName"), mobile = s(m, "mobile"), aad = s(m, "aadhaar"), pass = s(m, "password");
        if (name.isEmpty()) throw bad("Name is required");
        if (!mobile.matches("\\d{10}")) throw bad("Mobile must be 10 digits");
        if (!aad.matches("\\d{12}")) throw bad("Aadhaar must be 12 digits");
        if (pass.length() < 6) throw bad("Password must be at least 6 characters");
        if (users.findByUsername(mobile).isPresent()) throw bad("This mobile number is already registered");
        String type = s(m, "accountType");
        if (!List.of("SAVINGS", "JANDHAN", "SHG").contains(type)) type = "SAVINGS";
        User u = new User();
        u.username = mobile; u.mobile = mobile; u.aadhaar = aad; u.fullName = name; u.role = "CUSTOMER";
        u.address = s(m, "address"); u.nominee = s(m, "nominee");
        u.passwordHash = enc.encode(pass);
        users.save(u);
        Account a = new Account();
        a.accountNumber = "VB" + (100000 + accounts.count() + 1);
        a.userId = u.id; a.accountType = type; a.shgName = s(m, "shgName");
        a.balance = BigDecimal.ZERO.setScale(2); a.status = "PENDING"; a.createdAt = LocalDateTime.now();
        accounts.save(a);
        audit(mobile, "Account application " + a.accountNumber);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("accountNumber", a.accountNumber);
        r.put("message", "Application submitted. Account " + a.accountNumber + " will be active after bank approval.");
        return r;
    }

    public Map<String, Object> login(String un, String pw) {
        User u = users.findByUsername(un).orElseThrow(() -> bad("Invalid username or password"));
        if (u.locked) throw bad("Account locked after 3 wrong attempts. Please contact the bank.");
        if (!enc.matches(pw, u.passwordHash)) {
            u.failedAttempts++;
            if (u.failedAttempts >= 3) { u.locked = true; audit(un, "Login locked (3 wrong attempts)"); }
            users.save(u);
            throw bad(u.locked ? "Account locked after 3 wrong attempts." : "Invalid username or password. Attempts left: " + (3 - u.failedAttempts));
        }
        u.failedAttempts = 0;
        users.save(u);
        audit(un, "Login");
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("token", AuthStore.create(u.id));
        r.put("role", u.role);
        r.put("name", u.fullName);
        return r;
    }

    // ---------- money ----------
    @Transactional
    public Map<String, Object> cash(String no, Object amount, String kind, String desc, String by) {
        if (!List.of("DEPOSIT", "WITHDRAW", "SCHEME").contains(kind)) throw bad("Invalid transaction kind");
        BigDecimal x = amt(amount);
        Account a = active(no);
        BigDecimal before = a.balance;
        if (kind.equals("WITHDRAW")) {
            checkDebit(a, x);          // balance + minimum balance rule
            checkDailyLimit(a, x);     // daily limit rule
            a.balance = a.balance.subtract(x);
        } else a.balance = a.balance.add(x);
        accounts.save(a);
        record(a, kind, x, desc == null || desc.isBlank() ? "Cash " + kind.toLowerCase() + " at counter" : desc);
        if (kind.equals("WITHDRAW")) fraudCheck(a, x, before);
        audit(by, kind + " " + x + " " + no);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("balance", a.balance);
        r.put("message", kind + " successful. New balance: " + a.balance);
        return r;
    }

    @Transactional
    public void transfer(User u, String to, Object amount, String remark) {
        BigDecimal x = amt(amount);
        String fromNo = accNo(u);
        if (fromNo.equals(to)) throw bad("Cannot transfer to the same account");
        // Lock both accounts in a fixed order (smaller number first) so two transfers can never deadlock.
        Account from, dest;
        if (fromNo.compareTo(to) < 0) { from = active(fromNo); dest = active(to); }
        else { dest = active(to); from = active(fromNo); }
        checkDebit(from, x);
        checkDailyLimit(from, x);
        BigDecimal before = from.balance;
        from.balance = from.balance.subtract(x);
        dest.balance = dest.balance.add(x);
        accounts.save(from); accounts.save(dest);
        record(from, "TRANSFER_OUT", x, "To " + to + " " + remark);
        record(dest, "TRANSFER_IN", x, "From " + from.accountNumber + " " + remark);
        fraudCheck(from, x, before);
        audit(u.username, "Transfer " + x + " " + from.accountNumber + " -> " + to);
    }

    public List<Txn> statement(String no, int limit) {
        return txns.findByAccountNumberOrderByIdDesc(no, PageRequest.of(0, Math.max(1, Math.min(limit, 500))));
    }

    // ---------- loans ----------
    @Transactional
    public Loan applyLoan(User u, Map<String, Object> m) {
        Account a = active(accNo(u));
        String type = s(m, "loanType");
        if (!List.of("KCC", "GOLD", "PERSONAL").contains(type)) throw bad("Invalid loan type");
        int months;
        try { months = Integer.parseInt(s(m, "months")); } catch (Exception e) { throw bad("Invalid months"); }
        if (months < 1 || months > 120) throw bad("Months must be between 1 and 120");
        BigDecimal reqAmount = amt(m.get("amount"));
        BigDecimal acres = null;
        String crop = s(m, "crop");
        if ("KCC".equals(type)) {                       // KCC limit depends on land and crop
            try { acres = new BigDecimal(s(m, "acres")); } catch (Exception e) { throw bad("Enter your land in acres"); }
            BigDecimal limit = kccLimit(crop, acres);
            if (reqAmount.compareTo(limit) > 0) throw bad("Amount is more than your KCC limit of " + limit);
        }
        Loan l = new Loan();
        l.acres = acres; l.crop = "KCC".equals(type) ? crop : null;
        l.accountNumber = a.accountNumber; l.loanType = type; l.amount = reqAmount;
        l.months = months; l.purpose = s(m, "purpose"); l.cropSeason = s(m, "cropSeason");
        l.status = "PENDING"; l.createdAt = LocalDateTime.now();
        loans.save(l);
        audit(u.username, "Loan applied " + type + " " + l.amount);
        return l;
    }

    @Transactional
    public Loan approveLoan(Long id, Object rate, String by) {
        String accountNo = loans.accountNumberOf(id).orElseThrow(() -> bad("Loan not found"));
        Account a = active(accountNo);                       // lock account first (same order as repay)
        Loan l = loans.lockById(id).orElseThrow(() -> bad("Loan not found"));
        if (!"PENDING".equals(l.status)) throw bad("Loan is not pending");
        BigDecimal r;
        try { r = new BigDecimal(String.valueOf(rate)).setScale(2, RoundingMode.HALF_UP); } catch (Exception e) { throw bad("Invalid interest rate"); }
        if (r.signum() < 0 || r.compareTo(new BigDecimal("40")) > 0) throw bad("Interest rate must be 0 to 40");
        double p = l.amount.doubleValue(), rm = r.doubleValue() / 1200.0, n = l.months, total, emi;
        if ("KCC".equals(l.loanType)) {          // Kisan loan: simple interest, pay after harvest
            total = p + p * r.doubleValue() * n / 1200.0;
            emi = total;
        } else {                                  // normal EMI
            emi = rm == 0 ? p / n : p * rm * Math.pow(1 + rm, n) / (Math.pow(1 + rm, n) - 1);
            total = emi * n;
        }
        l.rate = r; l.emi = bd(emi); l.outstanding = bd(total); l.status = "ACTIVE";
        a.balance = a.balance.add(l.amount);
        accounts.save(a); loans.save(l);
        record(a, "LOAN_DISBURSE", l.amount, l.loanType + " loan #" + l.id + " disbursed");
        audit(by, "Loan approved #" + id + " rate " + r);
        return l;
    }

    @Transactional
    public void rejectLoan(Long id, String by) {
        Loan l = loans.lockById(id).orElseThrow(() -> bad("Loan not found"));
        if (!"PENDING".equals(l.status)) throw bad("Loan is not pending");
        l.status = "REJECTED";
        loans.save(l);
        audit(by, "Loan rejected #" + id);
    }

    @Transactional
    public Loan repay(User u, Long id, Object amount) {
        Account a = active(accNo(u));
        Loan l = loans.lockById(id).orElseThrow(() -> bad("Loan not found"));
        if (!l.accountNumber.equals(a.accountNumber)) throw bad("This is not your loan");
        if (!"ACTIVE".equals(l.status)) throw bad("Loan is not active");
        BigDecimal x = amt(amount);
        if (x.compareTo(l.outstanding) > 0) x = l.outstanding;
        if (a.balance.compareTo(x) < 0) throw bad("Insufficient balance");
        a.balance = a.balance.subtract(x);
        l.outstanding = l.outstanding.subtract(x);
        if (l.outstanding.signum() == 0) l.status = "CLOSED";
        accounts.save(a); loans.save(l);
        record(a, "LOAN_EMI", x, "Repayment loan #" + l.id);
        audit(u.username, "Loan repay #" + id + " " + x);
        return l;
    }

    // ---------- fixed deposit ----------
    @Transactional
    public FixedDeposit openFd(User u, Object amount, int months) {
        if (months < 3 || months > 120) throw bad("Months must be between 3 and 120");
        BigDecimal x = amt(amount);
        Account a = active(accNo(u));
        checkDebit(a, x);
        double rate = months < 12 ? 6.0 : (months < 24 ? 6.75 : 7.0);
        FixedDeposit f = new FixedDeposit();
        f.accountNumber = a.accountNumber; f.amount = x; f.months = months;
        f.rate = BigDecimal.valueOf(rate).setScale(2);
        f.maturityAmount = bd(x.doubleValue() * Math.pow(1 + rate / 400.0, months / 3.0));
        f.startDate = LocalDate.now(); f.maturityDate = f.startDate.plusMonths(months); f.status = "ACTIVE";
        a.balance = a.balance.subtract(x);
        accounts.save(a); fds.save(f);
        record(a, "FD_OPEN", x, "FD #" + f.id + " opened");
        audit(u.username, "FD opened " + x);
        return f;
    }

    @Transactional
    public Map<String, Object> closeFd(User u, Long id) {
        Account a = active(accNo(u));
        FixedDeposit f = fds.lockById(id).orElseThrow(() -> bad("FD not found"));
        if (!f.accountNumber.equals(a.accountNumber)) throw bad("This is not your FD");
        if (!"ACTIVE".equals(f.status)) throw bad("FD already closed");
        boolean matured = !LocalDate.now().isBefore(f.maturityDate);
        BigDecimal pay = matured ? f.maturityAmount : f.amount;   // premature close = principal only
        a.balance = a.balance.add(pay);
        f.status = "CLOSED";
        accounts.save(a); fds.save(f);
        record(a, "FD_CLOSE", pay, "FD #" + f.id + (matured ? " matured" : " closed early (principal only)"));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("message", (matured ? "FD matured. " : "FD closed early. ") + "Credited: " + pay);
        return r;
    }

    // ---------- rules: savings interest, minimum balance, daily limit ----------
    public Map<String, Object> rules() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("interestRate", interestRate); r.put("minBalance", minBalance);
        r.put("dailyLimit", dailyLimit); r.put("fraudLargeAmount", fraudLarge);
        return r;
    }

    /** Balance must be enough, and a Savings account must keep the minimum balance (Jan Dhan / SHG: no minimum). */
    void checkDebit(Account a, BigDecimal x) {
        if (a.balance.compareTo(x) < 0) throw bad("Insufficient balance");
        if ("SAVINGS".equals(a.accountType) && a.balance.subtract(x).compareTo(minBalance) < 0)
            throw bad("A Savings account must keep a minimum balance of " + minBalance + " (Jan Dhan accounts need no minimum)");
    }

    /** Withdrawals + transfers out of one account cannot cross the daily limit. */
    void checkDailyLimit(Account a, BigDecimal x) {
        BigDecimal used = txns.sumSince(a.accountNumber, List.of("WITHDRAW", "TRANSFER_OUT"), LocalDate.now().atStartOfDay());
        if (used == null) used = BigDecimal.ZERO;
        if (used.add(x).compareTo(dailyLimit) > 0)
            throw bad("Daily limit of " + dailyLimit + " exceeded. Already used today: " + used);
    }

    // ---------- monthly savings interest ----------
    @Scheduled(cron = "0 0 1 1 * *")   // 1st of every month, 01:00
    public void monthlyInterest() { creditInterestAll("system"); }

    public Map<String, Object> creditInterestAll(String by) {
        final String month = LocalDate.now().toString().substring(0, 7);
        TransactionTemplate tt = new TransactionTemplate(txm);
        int count = 0; BigDecimal total = BigDecimal.ZERO;
        for (Long id : accounts.activeIds()) {
            BigDecimal paid = tt.execute(st -> creditOne(id, month));   // one short transaction per account
            if (paid != null && paid.signum() > 0) { count++; total = total.add(paid); }
        }
        audit(by, "Interest for " + month + ": " + count + " accounts, total " + total);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("accounts", count); r.put("total", total);
        r.put("message", "Interest for " + month + " credited to " + count + " accounts (total " + total + "). An account gets it only once a month.");
        return r;
    }

    BigDecimal creditOne(Long id, String month) {
        Account a = accounts.lockById(id).orElse(null);
        if (a == null || !"ACTIVE".equals(a.status) || month.equals(a.lastInterestMonth)) return BigDecimal.ZERO;
        BigDecimal interest = a.balance.multiply(BigDecimal.valueOf(interestRate)).divide(new BigDecimal("1200"), 2, RoundingMode.HALF_UP);
        a.lastInterestMonth = month;
        if (interest.signum() > 0) {
            a.balance = a.balance.add(interest);
            record(a, "INTEREST", interest, "Monthly savings interest " + month);
        }
        accounts.save(a);
        return interest;
    }

    // ---------- fraud / suspicious alert (rule based) ----------
    void fraudCheck(Account a, BigDecimal x, BigDecimal before) {
        int score = 0; List<String> why = new ArrayList<>();
        if (x.compareTo(fraudLarge) >= 0) { score += 40; why.add("Large amount " + x); }
        if (before.signum() > 0 && x.compareTo(new BigDecimal("10000")) >= 0
                && x.multiply(new BigDecimal("100")).compareTo(before.multiply(new BigDecimal("90"))) >= 0) {
            score += 30; why.add("Almost the whole balance taken out");
        }
        long recent = txns.countSince(a.accountNumber, List.of("WITHDRAW", "TRANSFER_OUT"), LocalDateTime.now().minusMinutes(10));
        if (recent >= 3) { score += 30; why.add(recent + " debits in 10 minutes"); }
        if (score >= 30) {
            FraudAlert f = new FraudAlert();
            f.accountNumber = a.accountNumber; f.riskScore = score; f.amount = x;
            f.reason = String.join("; ", why); f.status = "OPEN"; f.createdAt = LocalDateTime.now();
            alerts.save(f);
            audit("system", "Fraud alert on " + a.accountNumber + ": " + f.reason);
        }
    }
    public List<FraudAlert> alertList() { return alerts.findTop100ByOrderByIdDesc(); }
    public void reviewAlert(Long id, String by) {
        FraudAlert f = alerts.findById(id).orElseThrow(() -> bad("Alert not found"));
        f.status = "REVIEWED";
        alerts.save(f);
        audit(by, "Fraud alert reviewed #" + id);
    }

    // ---------- KCC loan limit calculator and loan preview ----------
    static final Map<String, Integer> KCC_PER_ACRE = new LinkedHashMap<>();
    static {   // DEMO values (rupees per acre), not the official RBI scale of finance
        KCC_PER_ACRE.put("Wheat (Gehun)", 40000); KCC_PER_ACRE.put("Rice / Paddy (Dhan)", 45000);
        KCC_PER_ACRE.put("Sugarcane (Ganna)", 75000); KCC_PER_ACRE.put("Maize (Makka)", 35000);
        KCC_PER_ACRE.put("Mustard (Sarson)", 30000); KCC_PER_ACRE.put("Potato (Aloo)", 60000);
        KCC_PER_ACRE.put("Pulses (Dal)", 25000);
    }
    static final double KCC_DEMO_RATE = 7.0;
    public Map<String, Integer> kccCrops() { return KCC_PER_ACRE; }

    BigDecimal kccLimit(String crop, BigDecimal acres) {
        Integer per = KCC_PER_ACRE.get(crop);
        if (per == null) throw bad("Please select a crop");
        if (acres == null || acres.signum() <= 0 || acres.compareTo(new BigDecimal("500")) > 0) throw bad("Land must be between 0.1 and 500 acres");
        return acres.multiply(BigDecimal.valueOf(per)).setScale(2, RoundingMode.HALF_UP);
    }

    public Map<String, Object> kccLimitInfo(String crop, String acres, String months) {
        BigDecimal ac;
        try { ac = new BigDecimal(acres.trim()); } catch (Exception e) { throw bad("Enter your land in acres"); }
        int mo;
        try { mo = Integer.parseInt(months.trim()); } catch (Exception e) { mo = 12; }
        BigDecimal limit = kccLimit(crop, ac);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("crop", crop); r.put("acres", ac); r.put("perAcre", KCC_PER_ACRE.get(crop)); r.put("limit", limit);
        r.put("months", mo); r.put("rate", KCC_DEMO_RATE);
        r.put("totalPayable", bd(limit.doubleValue() * (1 + KCC_DEMO_RATE * mo / 1200.0)));
        return r;
    }

    public Map<String, Object> loanPreview(String type, String amount, String months, String rate) {
        if (!List.of("KCC", "GOLD", "PERSONAL").contains(type)) throw bad("Invalid loan type");
        BigDecimal p = amt(amount);
        int n; double rt;
        try { n = Integer.parseInt(months.trim()); rt = Double.parseDouble(rate.trim()); } catch (Exception e) { throw bad("Enter amount, months and rate"); }
        if (n < 1 || n > 120 || rt < 0 || rt > 40) throw bad("Months must be 1-120 and rate 0-40");
        double pr = p.doubleValue(), rm = rt / 1200.0, emi, total;
        if ("KCC".equals(type)) { total = pr + pr * rt * n / 1200.0; emi = total; }
        else { emi = rm == 0 ? pr / n : pr * rm * Math.pow(1 + rm, n) / (Math.pow(1 + rm, n) - 1); total = emi * n; }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("emi", bd(emi)); r.put("totalPayable", bd(total)); r.put("interest", bd(total - pr));
        return r;
    }

    // ---------- loan eligibility score (rule based, helps the manager) ----------
    public Map<String, Object> eligibility(Loan l) {
        int score = 0; List<String> why = new ArrayList<>();
        Account a = accounts.findByAccountNumber(l.accountNumber).orElse(null);
        if (a != null) {
            if ("ACTIVE".equals(a.status)) score += 10;
            double ratio = l.amount.signum() == 0 ? 0 : a.balance.doubleValue() / l.amount.doubleValue();
            int bal = (int) Math.min(30L, Math.round(ratio * 100));
            score += bal; why.add("Balance vs loan +" + bal);
            long days = a.createdAt == null ? 0 : ChronoUnit.DAYS.between(a.createdAt.toLocalDate(), LocalDate.now());
            int age = (int) Math.min(20L, days / 18);
            score += age; why.add("Account age " + days + " days +" + age);
        }
        long n = txns.countByAccountNumber(l.accountNumber);
        int act = (int) Math.min(20L, n * 2);
        score += act; why.add(n + " transactions +" + act);
        List<Loan> all = loans.findByAccountNumberOrderByIdDesc(l.accountNumber);
        long closed = all.stream().filter(x -> "CLOSED".equals(x.status)).count();
        long running = all.stream().filter(x -> "ACTIVE".equals(x.status)).count();
        if (closed > 0) { score += 20; why.add("Repaid an earlier loan +20"); }
        if (running > 0) { int pen = (int) (running * 15); score -= pen; why.add(running + " running loan(s) -" + pen); }
        score = Math.max(0, Math.min(100, score));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("score", score); r.put("rating", score >= 70 ? "HIGH" : (score >= 40 ? "MEDIUM" : "LOW"));
        r.put("details", String.join("; ", why));
        return r;
    }

    public List<Map<String, Object>> pendingLoanView() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Loan l : loans.findByStatus("PENDING")) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.id); m.put("accountNumber", l.accountNumber); m.put("loanType", l.loanType);
            m.put("amount", l.amount); m.put("months", l.months); m.put("cropSeason", l.cropSeason);
            m.put("purpose", l.purpose); m.put("acres", l.acres); m.put("crop", l.crop);
            m.putAll(eligibility(l));
            out.add(m);
        }
        return out;
    }

    // ---------- password change / reset, staff list ----------
    public void changePassword(User u, String oldPw, String newPw) {
        User x = users.findById(u.id).orElseThrow(() -> bad("User not found"));
        if (!enc.matches(oldPw == null ? "" : oldPw, x.passwordHash)) throw bad("Old password is wrong");
        if (newPw == null || newPw.length() < 6) throw bad("New password must be at least 6 characters");
        if (newPw.equals(oldPw)) throw bad("New password must be different from the old one");
        x.passwordHash = enc.encode(newPw);
        users.save(x);
        audit(x.username, "Password changed");
    }

    public String resetPassword(Long userId, String by) {
        User x = users.findById(userId).orElseThrow(() -> bad("User not found"));
        if ("ADMIN".equals(x.role)) throw bad("Admin password cannot be reset here");
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom rnd = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(chars.charAt(rnd.nextInt(chars.length())));
        x.passwordHash = enc.encode(sb.toString());
        x.locked = false; x.failedAttempts = 0;
        users.save(x);
        audit(by, "Password reset for " + x.username);
        return sb.toString();
    }

    public List<Map<String, Object>> employees() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (User e : users.findByRole("EMPLOYEE")) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.id); m.put("username", e.username); m.put("fullName", e.fullName);
            m.put("mobile", e.mobile); m.put("locked", e.locked);
            out.add(m);
        }
        return out;
    }

    // ---------- PDF passbook ----------
    public byte[] passbookPdf(String no) {
        Account a = accounts.findByAccountNumber(no).orElseThrow(() -> bad("Account not found: " + no));
        User u = users.findById(a.userId).orElse(null);
        List<Txn> list = new ArrayList<>(txns.findByAccountNumberOrderByIdDesc(no, PageRequest.of(0, 200)));
        Collections.reverse(list);
        return pdf.passbook(a, u == null ? "" : String.valueOf(u.fullName), list);
    }

    // ---------- complaints ----------
    public Complaint addComplaint(User u, String msg) {
        if (msg == null || msg.isBlank()) throw bad("Message is required");
        Complaint c = new Complaint();
        c.userId = u.id; c.username = u.fullName + " (" + u.username + ")"; c.message = msg.trim();
        c.status = "OPEN"; c.createdAt = LocalDateTime.now();
        return complaints.save(c);
    }
    public void replyComplaint(Long id, String reply, String by) {
        Complaint c = complaints.findById(id).orElseThrow(() -> bad("Complaint not found"));
        c.reply = reply; c.status = "RESOLVED";
        complaints.save(c);
        audit(by, "Complaint replied #" + id);
    }

    // ---------- staff / admin ----------
    @Transactional
    public Account accountAction(Long id, String action, String by) {
        Account a = accounts.lockById(id).orElseThrow(() -> bad("Account not found"));
        switch (action) {
            case "approve": if (!"PENDING".equals(a.status)) throw bad("Not pending"); a.status = "ACTIVE"; break;
            case "reject": if (!"PENDING".equals(a.status)) throw bad("Not pending"); a.status = "REJECTED"; break;
            case "block": a.status = "BLOCKED"; break;
            case "unblock": a.status = "ACTIVE"; break;
            default: throw bad("Invalid action");
        }
        accounts.save(a);
        audit(by, "Account " + a.accountNumber + " -> " + a.status);
        return a;
    }

    public void unlockUser(Long id, String by) {
        User u = users.findById(id).orElseThrow(() -> bad("User not found"));
        u.locked = false; u.failedAttempts = 0;
        users.save(u);
        audit(by, "Unlocked user " + u.username);
    }

    public List<Map<String, Object>> customers(String q) {
        String k = q == null ? "" : q.toLowerCase().trim();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Account a : accounts.findAll()) {
            User u = users.findById(a.userId).orElse(null);
            if (u == null) continue;
            String hay = (u.fullName + " " + u.mobile + " " + a.accountNumber).toLowerCase();
            if (!k.isEmpty() && !hay.contains(k)) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.id); m.put("userId", u.id); m.put("accountNumber", a.accountNumber);
            m.put("name", u.fullName); m.put("mobile", u.mobile); m.put("aadhaar", u.aadhaar);
            m.put("type", a.accountType); m.put("shgName", a.shgName); m.put("status", a.status);
            m.put("balance", a.balance); m.put("locked", u.locked);
            out.add(m);
        }
        return out;
    }

    public List<Map<String, Object>> pendingAccounts() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> m : customers("")) if ("PENDING".equals(m.get("status"))) out.add(m);
        return out;
    }

    public List<Loan> pendingLoans() { return loans.findByStatus("PENDING"); }
    public List<Loan> loansOf(String no) { return loans.findByAccountNumberOrderByIdDesc(no); }
    public List<FixedDeposit> fdsOf(String no) { return fds.findByAccountNumberOrderByIdDesc(no); }
    public List<Complaint> complaintsOf(Long uid) { return complaints.findByUserIdOrderByIdDesc(uid); }
    public List<Complaint> allComplaints() { return complaints.findAll(Sort.by(Sort.Direction.DESC, "id")); }
    public List<AuditLog> auditLog() { return audits.findTop100ByOrderByIdDesc(); }

    public void createEmployee(Map<String, Object> m, String by) {
        String un = s(m, "username"), pw = s(m, "password"), name = s(m, "fullName");
        if (un.length() < 3 || name.isEmpty()) throw bad("Username and name required");
        if (pw.length() < 6) throw bad("Password must be at least 6 characters");
        if (users.findByUsername(un).isPresent()) throw bad("Username already exists");
        User u = new User();
        u.username = un; u.fullName = name; u.mobile = s(m, "mobile"); u.role = "EMPLOYEE";
        u.passwordHash = enc.encode(pw);
        users.save(u);
        audit(by, "Employee created " + un);
    }

    public Map<String, Object> report() {
        BigDecimal totalBal = BigDecimal.ZERO; int active = 0, pending = 0;
        for (Account a : accounts.findAll()) {
            if ("ACTIVE".equals(a.status)) { active++; totalBal = totalBal.add(a.balance); }
            if ("PENDING".equals(a.status)) pending++;
        }
        BigDecimal outstanding = BigDecimal.ZERO; int activeLoans = 0;
        for (Loan l : loans.findByStatus("ACTIVE")) { activeLoans++; outstanding = outstanding.add(l.outstanding); }
        BigDecimal fdTotal = BigDecimal.ZERO; int activeFd = 0;
        for (FixedDeposit f : fds.findAll()) if ("ACTIVE".equals(f.status)) { activeFd++; fdTotal = fdTotal.add(f.amount); }
        List<Txn> all = txns.findAll();
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> days = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            BigDecimal dep = BigDecimal.ZERO, wd = BigDecimal.ZERO;
            for (Txn t : all) {
                if (!t.createdAt.toLocalDate().equals(d)) continue;
                if ("DEPOSIT".equals(t.type) || "SCHEME".equals(t.type)) dep = dep.add(t.amount);
                if ("WITHDRAW".equals(t.type)) wd = wd.add(t.amount);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString()); m.put("deposit", dep); m.put("withdraw", wd);
            days.add(m);
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("totalAccounts", accounts.count()); r.put("activeAccounts", active); r.put("pendingAccounts", pending);
        r.put("totalDeposits", totalBal); r.put("activeLoans", activeLoans); r.put("loanOutstanding", outstanding);
        r.put("pendingLoans", loans.findByStatus("PENDING").size()); r.put("activeFds", activeFd); r.put("fdAmount", fdTotal);
        r.put("totalTransactions", all.size()); r.put("openAlerts", alerts.countByStatus("OPEN")); r.put("last7days", days);
        return r;
    }
}
