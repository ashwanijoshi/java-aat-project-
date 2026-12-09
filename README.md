# FinTrack — Personal Expense Tracker & Budget Management System

> **Tagline:** *"Take Control of Your Money."*  
> **Course:** Object-Oriented Programming in Java (BMSCE 2nd Year) — Alternative Assessment Task (AAT) Project  
> **Architecture:** Spring Boot 3.x (Java 25) REST Backend + React 18 / TypeScript / Vite / Tailwind CSS Frontend + MySQL 8 + Flyway

---

## 1. Project Introduction & Problem Statement

Managing personal finances across multiple bank accounts, cash wallets, credit cards, and digital payment systems (UPI) is challenging. Most college students and working professionals struggle with:
1. **Unmonitored Cash Drain:** No visibility into minor everyday digital transactions.
2. **Budget Breaches:** Finding out that an expense limit was exceeded only after funds are gone.
3. **Savings Indiscipline:** Setting financial targets without clear tracking or progress estimation.
4. **Scattered Transaction Records:** Juggling multiple banking apps without a unified view.

**FinTrack** solves this by providing a unified, fintech SaaS dashboard that centralizes accounts, automates recurring payments, computes live budgets with automated threshold warnings (75%, 90%, 100%), and provides rule-based insights.

---

## 2. Key Features

- **Multi-Account Tracking:** Bank accounts, Cash, UPI, Credit Cards, and Wallets with atomic transfers.
- **Transaction Engine:** Categorized income, expenses, and inter-account transfers.
- **Budget Intelligence:** Custom monthly and category budgets with automatic alerts.
- **Savings Goals:** Visual milestone tracker with target dates and contribution logs.
- **Automated Recurring Transactions:** Daily, weekly, monthly, and yearly recurring schedules.
- **Smart Rule-Based Analytics:** Dynamic calculation of savings rate, category breakdown, and month-over-month trends.
- **Security & Authorization:** BCrypt password hashing, stateless JWT authentication, and strict user-ownership validation.
- **Indian Financial Localization:** Formatted with Indian Rupee (INR ₹) and lakh/crore grouping (`₹1,50,000.00`).

---

## 3. Technology Stack

### Backend
- **Language:** Java 25 LTS
- **Framework:** Spring Boot 3.5.16 (Spring Web, Spring Security, Spring Data JPA, Spring Validation)
- **Database:** MySQL 8.0 & H2 Database (for in-memory unit/integration tests)
- **Migrations:** Flyway DB (`V1__init_schema.sql`, `V2__seed_default_categories.sql`)
- **Security:** Stateless JWT (`io.jsonwebtoken:jjwt`), BCrypt Password Encoder
- **Reporting:** Apache Commons CSV & iText PDF
- **Documentation:** SpringDoc OpenAPI 3 / Swagger UI (`/swagger-ui.html`)

### Frontend
- **Framework:** React 18 + TypeScript + Vite
- **Styling:** Tailwind CSS + PostCSS + Dark & Light Mode Theme Support
- **Charts:** Recharts (Area charts, Bar charts, Donut charts)
- **Icons:** Lucide React
- **HTTP Client:** Axios with JWT request interceptors
- **Routing:** React Router v6

### DevOps & Deployment
- **Containerization:** Multi-stage Dockerfiles for backend and frontend
- **Orchestration:** Docker Compose with health checks and persistent MySQL volume
- **Reverse Proxy:** Nginx

---

## 4. System Architecture

```mermaid
flowchart TD
    Client["Client Browser (React + TypeScript + Tailwind)"] -->|HTTP / JSON (Port 5173 / 80)| Nginx["Nginx Reverse Proxy"]
    Nginx -->|Proxy /api/v1/*| SpringBoot["Spring Boot REST API (Port 8080)"]
    
    subgraph Spring Boot Backend
        Security["JwtAuthenticationFilter & SecurityConfig"] --> Controllers["REST Controllers"]
        Controllers --> Services["Business Logic Services"]
        Services --> Repositories["Spring Data JPA Repositories"]
        Scheduler["RecurringTransactionScheduler"] --> Services
    end
    
    Repositories -->|JDBC / Flyway Migrations| MySQL[("MySQL 8.0 Database (Port 3306)")]
```

---

## 5. Database Schema & ER Diagram

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    USERS ||--o{ TRANSACTIONS : records
    USERS ||--o{ BUDGETS : defines
    USERS ||--o{ SAVINGS_GOALS : targets
    USERS ||--o{ RECURRING_TRANSACTIONS : schedules
    USERS ||--o{ NOTIFICATIONS : receives
    CATEGORIES ||--o{ TRANSACTIONS : classifies
    CATEGORIES ||--o{ BUDGETS : limits
    ACCOUNTS ||--o{ TRANSACTIONS : "source account"
    ACCOUNTS ||--o{ TRANSACTIONS : "destination account"
    SAVINGS_GOALS ||--o{ GOAL_CONTRIBUTIONS : receives

    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar currency
        varchar theme
    }

    ACCOUNTS {
        bigint id PK
        bigint user_id FK
        varchar name
        varchar type
        decimal balance
        varchar currency
    }

    TRANSACTIONS {
        bigint id PK
        bigint user_id FK
        bigint account_id FK
        bigint to_account_id FK
        bigint category_id FK
        varchar type
        decimal amount
        date transaction_date
        varchar title
    }

    BUDGETS {
        bigint id PK
        bigint user_id FK
        bigint category_id FK
        varchar name
        decimal amount
        date start_date
        date end_date
    }

    SAVINGS_GOALS {
        bigint id PK
        bigint user_id FK
        varchar name
        decimal target_amount
        decimal current_amount
        date target_date
        varchar status
    }
```

---

## 6. API Endpoints Reference

| Module | Method | Endpoint | Description |
|---|---|---|---|
| **Auth** | `POST` | `/api/v1/auth/register` | Register new user & seed default accounts |
| **Auth** | `POST` | `/api/v1/auth/login` | Authenticate and obtain JWT token |
| **Auth** | `GET` | `/api/v1/auth/me` | Fetch authenticated user profile |
| **Accounts** | `GET` | `/api/v1/accounts` | List user accounts (Bank, Cash, UPI) |
| **Accounts** | `POST` | `/api/v1/accounts` | Create new custom financial account |
| **Transactions** | `GET` | `/api/v1/transactions` | Search, filter, and paginate transactions |
| **Transactions** | `POST` | `/api/v1/transactions` | Record Income, Expense, or Transfer |
| **Budgets** | `GET` | `/api/v1/budgets` | Fetch active budgets with % spent & alerts |
| **Budgets** | `POST` | `/api/v1/budgets` | Set overall or category-level budget |
| **Savings** | `GET` | `/api/v1/savings-goals` | List savings goals & progress |
| **Savings** | `POST` | `/api/v1/savings-goals/{id}/contribute` | Deposit savings from an account |
| **Recurring** | `GET` | `/api/v1/recurring` | List automated recurring rules |
| **Recurring** | `PATCH` | `/api/v1/recurring/{id}/toggle` | Pause or resume recurring schedule |
| **Analytics** | `GET` | `/api/v1/analytics/dashboard` | Main dashboard summary & smart insights |
| **Analytics** | `GET` | `/api/v1/analytics/export/csv` | Download CSV transaction statement |

---

## 7. How to Run Locally

### Option A: Running with Docker Compose (Recommended)

1. Make sure Docker Desktop is running.
2. In the project root, run:
   ```bash
   docker compose up --build
   ```
3. Open your browser:
   - **Frontend UI:** `http://localhost:5173` or `http://localhost`
   - **Backend API Docs:** `http://localhost:8080/swagger-ui.html`
   - **MySQL:** `localhost:3306` (`fintrack_user` / `fintrack_pass`)

### Option B: Running Manually (Development Mode)

#### 1. Setup MySQL Database
```sql
CREATE DATABASE fintrack_db;
CREATE USER 'fintrack_user'@'localhost' IDENTIFIED BY 'fintrack_pass';
GRANT ALL PRIVILEGES ON fintrack_db.* TO 'fintrack_user'@'localhost';
FLUSH PRIVILEGES;
```

#### 2. Run Spring Boot Backend
```bash
cd backend
mvn clean spring-boot:run
```

#### 3. Run React Frontend
```bash
cd frontend
npm install
npm run dev
```
Access the application at `http://localhost:5173`.
