# FinTrack — System Architecture, UML & Technical Documentation

This document contains the complete software engineering artifacts, UML diagrams, class hierarchy, sequence flows, and design rationale for the **FinTrack Personal Expense Tracker and Budget Management System**.

---

## 1. UML Use Case Diagram

```mermaid
flowchart LR
    User((User / Account Holder))
    
    subgraph FinTrack System Boundary
        UC1[Register & Authenticate]
        UC2[Manage Accounts - Bank, Cash, UPI]
        UC3[Log Income & Expenses]
        UC4[Atomic Transfer Between Accounts]
        UC5[Configure Category & Overall Budgets]
        UC6[Track Savings Goals & Deposit Funds]
        UC7[Schedule Recurring Transactions]
        UC8[View Analytics & Export CSV Statements]
        UC9[Receive Budget Threshold Notifications]
    end

    User --> UC1
    User --> UC2
    User --> UC3
    User --> UC4
    User --> UC5
    User --> UC6
    User --> UC7
    User --> UC8
    User --> UC9
```

---

## 2. Object-Oriented Class Hierarchy (Backend)

The project leverages core Java OOP principles:
- **Encapsulation:** Entity attributes are protected with strict getters/setters, transactional service methods protect domain invariants.
- **Inheritance & Polymorphism:** Custom runtime exception hierarchy (`ResourceNotFoundException`, `BadRequestException`, `UnauthorizedException`), Spring Security `UserDetails` implementation (`UserPrincipal`), and repository abstractions (`JpaRepository`, `JpaSpecificationExecutor`).
- **Separation of Concerns:** Distinct separation between REST Controllers, DTOs, Service Layer, and JPA Entities.

```mermaid
classDiagram
    class User {
        -Long id
        -String fullName
        -String email
        -String passwordHash
        -String currency
        -String theme
        +getId() Long
        +getEmail() String
    }

    class Account {
        -Long id
        -User user
        -String name
        -AccountType type
        -BigDecimal balance
        -boolean active
        +setBalance(BigDecimal)
    }

    class Transaction {
        -Long id
        -User user
        -Account account
        -Account toAccount
        -Category category
        -TransactionType type
        -BigDecimal amount
        -LocalDate transactionDate
    }

    class Budget {
        -Long id
        -User user
        -Category category
        -BigDecimal amount
        -LocalDate startDate
        -LocalDate endDate
        -boolean notified75
        -boolean notified90
        -boolean notified100
    }

    class SavingsGoal {
        -Long id
        -User user
        -BigDecimal targetAmount
        -BigDecimal currentAmount
        -GoalStatus status
    }

    User "1" --> "*" Account
    User "1" --> "*" Transaction
    User "1" --> "*" Budget
    User "1" --> "*" SavingsGoal
    Account "1" --> "*" Transaction : source
    Account "0..1" --> "*" Transaction : destination
```

---

## 3. Sequence Diagram: Atomic Financial Transfer

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Client as React Frontend
    participant Controller as TransactionController
    participant Service as TransactionService
    participant AccRepo as AccountRepository
    participant TxRepo as TransactionRepository
    participant DB as MySQL Database

    User->>Client: Enters transfer details (₹5,000 from Bank to UPI)
    Client->>Controller: POST /api/v1/transactions
    Controller->>Service: createTransaction(userId, request)
    
    rect rgb(240, 248, 255)
        note right of Service: @Transactional Atomic Boundary
        Service->>AccRepo: findByIdAndUserId(sourceId, userId)
        Service->>AccRepo: findByIdAndUserId(destId, userId)
        Service->>Service: Check sufficient balance & deduct from source
        Service->>Service: Credit to destination account
        Service->>AccRepo: save(sourceAccount)
        Service->>AccRepo: save(destAccount)
        Service->>TxRepo: save(transaction)
    end
    
    Service-->>Controller: TransactionResponse
    Controller-->>Client: 200 OK (ApiResponse)
    Client-->>User: Balance updated & Transfer recorded
```

---

## 4. Sequence Diagram: Budget Threshold Warning Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Client as React Frontend
    participant TxService as TransactionService
    participant BudgetService as BudgetService
    participant NotifService as NotificationService
    participant DB as MySQL Database

    User->>Client: Submits ₹1,500 Grocery expense
    Client->>TxService: Record Expense
    TxService->>DB: Save transaction & deduct account balance
    TxService->>BudgetService: checkBudgetsOnExpense(userId, amount, category)
    BudgetService->>DB: Calculate current total spent in period
    
    alt Spent >= 75% and not notified
        BudgetService->>NotifService: createNotification("Budget Warning (75%)")
        BudgetService->>DB: update notified75 = true
    else Spent >= 90% and not notified
        BudgetService->>NotifService: createNotification("Budget Warning (90%)")
        BudgetService->>DB: update notified90 = true
    else Spent >= 100% and not notified
        BudgetService->>NotifService: createNotification("Budget Exceeded (100%)")
        BudgetService->>DB: update notified100 = true
    end

    NotifService-->>User: In-App Notification created
```
