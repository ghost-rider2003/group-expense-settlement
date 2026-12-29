# Group Expense Settlement System (SettleUp)

A deterministic, mobile-first Java web application that turns shared group expenses into an exact, minimal person-to-person settlement plan (`Record -> Calculate -> Settle`).

## Architecture & FY MCA Syllabus Mapping
- **Core Java (`MCABR1`):** Immutable domain records (`Trip`, `Member`, `Expense`), `long` paise integer-only money, `SplitStrategy` polymorphism (`Equal`, `Exact`, `Percentage`), and custom exceptions (`InvalidAmountException`, `InvalidSplitException`, `InactiveMemberException`).
- **Advanced Data Structures (`MCAL11`):**
  - `MaxHeap` (`reheapUp` / `reheapDown`) for $O(n \log n)$ greedy creditor/debtor settlement.
  - `DebtGraph` (`long[][]` Adjacency Matrix + DFS cycle detection + BFS reachability) to verify zero cycles and exact balance conservation.
  - `UndoStack` (LIFO), `AuditQueue` (FIFO), and `ExpenseSorterAndSearcher` (QuickSort + Binary Search).
- **Advanced Java (`MCA12` / `MCAL12`):** Spring Boot 3.4 REST API, Spring IoC/DI, Spring AOP (`AuditLoggingAspect`), Spring JDBC (`JdbcTemplate`, `RowMapper`, parameterized queries), and Mobile-First HTML/CSS/JS UI.

## Run Locally (H2 Database)
```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
Open `http://localhost:8080` in your browser (or mobile browser on the same Wi-Fi).

## Deploy with GitHub + Supabase (PostgreSQL)
1. **Database:** Schema `groupsettle` is migrated on Supabase PostgreSQL (`trips`, `invite_tokens`, `members`, `expenses`, `expense_payers`, `expense_shares`, `settlement_payments`, `activity_events`).
2. **Container Hosting (Render / Railway / Fly.io):** Connect this GitHub repository (uses the included `Dockerfile`) and set:
   - `SPRING_PROFILES_ACTIVE=prod`
   - `DB_URL=jdbc:postgresql://<supabase-host>:5432/postgres?sslmode=require`
   - `DB_USER=<postgres-user>`
   - `DB_PASSWORD=<postgres-password>`
