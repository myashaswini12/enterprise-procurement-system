# Architecture

## Layers
```
Browser (HTML / CSS / JS)
      |  REST + JSON, header "Authorization: Bearer <JWT>"
      v
JwtAuthFilter  ->  SecurityConfig (role rules)
      v
Controller  ->  Service (business rules, workflow engine, audit)  ->  Repository  ->  MySQL
```
- Controllers only receive requests and return JSON.
- Services hold all business rules (approval chain, PO lifecycle, dashboard numbers).
- Repositories are Spring Data interfaces; Hibernate creates the SQL.

## Requisition workflow
```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PENDING_APPROVAL: submit
    PENDING_APPROVAL --> PENDING_APPROVAL: approve (next level)
    PENDING_APPROVAL --> APPROVED: approve (last level)
    PENDING_APPROVAL --> REJECTED: reject
```

## Purchase order lifecycle
```mermaid
stateDiagram-v2
    [*] --> CREATED: create from APPROVED requisition
    CREATED --> SENT: send
    CREATED --> CANCELLED: cancel
    SENT --> CANCELLED: cancel
    SENT --> PARTIALLY_RECEIVED: receive some items
    SENT --> COMPLETED: receive all items
    PARTIALLY_RECEIVED --> COMPLETED: receive the rest
```

## Database (ER diagram)
```mermaid
erDiagram
    DEPARTMENTS ||--o{ USERS : has
    USERS ||--o{ PURCHASE_REQUISITIONS : requests
    CATEGORIES ||--o{ PURCHASE_REQUISITIONS : classifies
    SUPPLIERS |o--o{ PURCHASE_REQUISITIONS : "preferred"
    PURCHASE_REQUISITIONS ||--|{ REQUISITION_ITEMS : contains
    PURCHASE_REQUISITIONS ||--o{ APPROVAL_STEPS : "approved through"
    PURCHASE_REQUISITIONS ||--o| PURCHASE_ORDERS : "becomes"
    SUPPLIERS ||--o{ PURCHASE_ORDERS : receives
    PURCHASE_ORDERS ||--|{ PURCHASE_ORDER_ITEMS : contains
```

## Security
| Rule | Where |
|---|---|
| Passwords stored as BCrypt hashes | `DataLoader`, `AuthController` |
| Login returns a signed JWT (8 hours) | `JwtService` |
| Every `/api/**` call except login needs a valid token | `SecurityConfig` |
| Role rules per endpoint | `SecurityConfig` (and again inside the services) |
| Who did what is recorded | `AuditService`, table `audit_logs` |

| Role | Can do |
|---|---|
| EMPLOYEE | Create and submit requisitions, view suppliers, view purchase orders, see dashboard |
| MANAGER | Approve level 1 for own department, approve/block suppliers, download reports |
| FINANCE | Approve level 2, create/send/receive/cancel purchase orders, download reports |
| ADMIN | Approve level 3, everything above, audit log, add departments and categories |

## Integration
All features are REST APIs documented at `/swagger-ui.html`. Another system can call
`POST /api/auth/login`, take the token, and call any endpoint it is allowed to use.

## Email alerts
`RequisitionService` and `PurchaseOrderService` call `NotificationService` (who gets what), which calls `EmailService`
(sends in the background with `@Async`). If SMTP is off, the email is only logged and saved in the audit log.
A mail failure can never break an approval or an order.
