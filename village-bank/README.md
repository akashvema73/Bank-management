# Gram Bank - Village Bank Management System
Java 17 + Spring Boot 3 + MySQL + HTML/CSS/JavaScript (frontend `static/` folder me hai, alag server nahi chahiye)

## Run karne ke steps
1. **Install karo:** JDK 17+, Maven (ya IntelliJ / Eclipse / STS jisme Maven built-in hai), MySQL + MySQL Workbench
2. **MySQL Workbench** kholo, apne local server se connect karo.
   - (Optional) `database/village_bank.sql` open karke run karo. Database `village_bank` ban jaayega.
   - Agar skip karoge to Spring Boot khud database aur tables bana dega.
3. `src/main/resources/application.properties` me **`spring.datasource.password`** apna MySQL password likho.
4. Run:
   - Terminal: `mvn spring-boot:run
   - ya IDE me `VillageBankApplication.java` ko Run karo
5. Browser me kholo: **http://localhost:8080**

## Default logins
| Role | Username | Password |
|---|---|---|
| Admin (Manager) | admin | admin123 |
| Employee / Bank Mitra | employee | emp123 |
| Customer | khud "Open Account" se banao (mobile = username) | jo set karo |

## Demo flow (viva me ye dikhao)
1. "Open Account" se 2 customer banao (alag mobile numbers).
2. `employee` se login -> Pending Accounts -> Approve karo.
3. Cash Counter -> Deposit karo, PM-Kisan scheme credit karo.
4. Customer login -> Transfer, Statement (Print Passbook), FD, Loan apply.
5. `admin` login -> Loans -> interest rate daal ke Approve; Reports, Audit Log, Employees.
6. 3 baar galat password dalo -> account lock -> admin Customers me "Unlock login".

## Features
Customer: account opening, balance, mini statement, passbook print, transfer, loan (KCC/Gold/Personal), loan repayment, FD (open/close), complaints, profile, Hindi/English.
Village: KCC loan (simple interest, harvest ke baad payment), Jan Dhan zero-balance, SHG account, Govt scheme credit (PM-Kisan etc.), Bank Mitra doorstep cash entry.
Admin/Staff: account approve/reject/block, customer search, cash counter, loan approval with interest rate, reports (7-day chart), audit log, employee management, complaint reply, login unlock.
Security: BCrypt password hash, 3 wrong attempt lock, role-based access, 30 min session timeout, audit log.

## Database tables
users, accounts, transactions, loans, fixed_deposits, complaints, audit_logs
(accounts.user_id -> users.id; baaki tables account_number se linked)

## Common errors
- `Access denied for user 'root'` -> application.properties me password galat hai.
- `Communications link failure` -> MySQL service band hai, start karo.
- Port 8080 busy -> `server.port=8081` kar do.

## Naye features (v2)
### 1. Hindi Voice Assistant (Customer page > "Voice Assistant")
- Mic dabakar Hindi me bolo: "balance batao", "statement", "loan", "FD", "khata number". App Hindi me bolkar jawab deta hai.
- Mic na chale to buttons ya text box se bhi chalta hai. Ye sirf jaankari batata hai, paise nahi bhejta (isliye safe).
- Mic ke liye Chrome/Edge aur internet chahiye (browser ki speech service use hoti hai). Voice jawab ke liye Windows/Chrome me Hindi voice honi chahiye.

### 2. Race condition fix (ek hi account par ek saath kai request)
- Account row par database lock (`SELECT ... FOR UPDATE`): deposit, withdraw, transfer, loan, repay, FD ab ek ke baad ek chalte hain.
- Transfer me dono accounts hamesha sorted order me lock hote hain, isliye deadlock nahi hota.
- Loan approve ek hi baar chalta hai (double disbursal nahi).
- Lock timeout / deadlock par user ko "Server is busy, please try again" (HTTP 409) message milta hai.
- Frontend me double-click par dusri POST/PUT request ruk jaati hai.
- Test: `mvn test` (MySQL chalu hona chahiye). `ConcurrencyTest` Rs.1000 balance par Rs.500 aur Rs.700 ek saath nikalta hai. Sahi result: sirf ek success, balance 500 ya 300.

## Naye features (extra)

### 1. Hindi Voice Assistant (Customer page > "Voice Assistant")
- Mic dabao aur Hindi me bolo: "balance batao", "statement", "loan", "FD", "khata number" (ya Devanagari me: "बैलेंस बताओ").
- Jawab screen par likha aata hai aur Hindi me bolkar bhi sunaya jaata hai.
- Mic ke liye Chrome/Edge aur internet chahiye. Mic na chale to neeche wale buttons ya text box se pooch sakte ho.
- Ye assistant sirf jaankari batata hai (paise nahi bhejta), isliye surakshit hai.

### 2. Race condition fix (do log ek saath paisa nikalein to bhi balance sahi)
- Account par **row lock** (SELECT ... FOR UPDATE): jo request pehle aayi wo kaam kare, doosri uske baad naya balance dekhe.
- Transfer me dono accounts ek fixed order me lock hote hain, isliye **deadlock** nahi hota.
- Loan approve/repay, FD close aur account block/approve me bhi lock hai.
- Server busy ho to user ko "please try again" (409) message milta hai.
- Double-click bachaav: ek POST/PUT chal raha ho to doosra tab tak nahi jaata.
- Test: `src/test/java/com/villagebank/ConcurrencyTest.java` (balance 1000, 500 aur 700 ek saath).
  MySQL chalu rakhkar `mvn test` chalao. Sahi result: sirf ek withdrawal safal, balance 500 ya 300.

Note: In dono features ko is zip me likha gaya hai, lekin Java yahan chalakar test nahi hua. Apne system par ek baar chalakar dekh lena.

## Naye features (batch 2, from Bank_New_Features.xlsx)

| Feature | Kahan dikhta hai | Kaise kaam karta hai |
|---|---|---|
| Savings interest | Admin > Rules and Interest | Har mahine 4% saal ka interest, 1 tarikh ko apne aap, ya button se. Ek account ko mahine me ek hi baar milta hai |
| Minimum balance | Withdraw, transfer, FD | Savings account me Rs 500 rakhna zaroori. Jan Dhan aur SHG me koi minimum nahi |
| Daily limit | Withdraw + transfer | Ek din me Rs 50,000 se zyada nahi (ek account) |
| KCC loan limit calculator | Customer > Loans | Fasal + acres chuno, limit aur kul payable dikhta hai. KCC apply me limit se zyada amount nahi chalta |
| EMI preview | Customer > Loans | "Show EMI" button se pehle hi EMI dekho |
| Fraud alert | Admin > Fraud Alerts | Bada amount, lagbhag poora balance, ya 10 min me 3+ debit. Paisa roka nahi jaata, sirf alert aata hai |
| Loan eligibility score | Admin > Loans | 0-100 score (HIGH / MEDIUM / LOW). Rule-based hai, asli AI nahi |
| Password change | Customer > Profile, Staff > Change Password | Purana password dalke naya set karo |
| Admin password reset | Admin > Customers, Employees | 8 akshar ka temporary password ek baar dikhta hai, login lock bhi khul jaata hai |
| Staff login unlock | Admin > Employees | Locked employee ko button se unlock karo |
| PDF passbook | Customer > Statement, Staff > Passbook | PDF file download hoti hai (English text) |

Rules ki values `src/main/resources/application.properties` me `bank.*` se badal sakte ho.
Naye tables/columns (fraud_alerts, accounts.last_interest_month, loans.acres/crop) Spring Boot khud bana deta hai.
Maven pehli baar OpenPDF library download karega (internet chahiye).

Note: ye code likha gaya hai lekin Java me chalakar test nahi hua. Apne system par ek baar sab check karo.

## QR system (batch 3)

- **My QR** tab (Customer): apna QR dikhta hai (sirf account number, jaise `GRAMBANK:VB100001`). **Download QR** se PNG save hoti hai, **Print** se print.
- **Transfer** page: **Scan QR (camera)** ya **Upload QR picture**. QR padhte hi account number apne aap bhar jata hai. Amount aap khud daalte ho, isliye scan se paisa nahi katta.
- **Staff**: Cash Counter aur Passbook me bhi **Scan QR** button hai.
- Libraries `js/qrcode.js` (MIT) aur `js/jsQR.js` (Apache-2.0) project ke andar hi hain, internet nahi chahiye. Backend me koi badlav nahi.
- Camera sirf `localhost` ya HTTPS par chalta hai (Chrome/Edge). Camera na ho to "Upload QR picture" use karo.
