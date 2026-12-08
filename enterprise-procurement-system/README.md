# Enterprise Procurement System (all milestones)

Java 17 | Spring Boot 3 | Hibernate/JPA | MySQL | REST API | Spring Security + JWT | plain HTML/CSS/JS front end

## Run it in Eclipse
1. Install JDK 17+ and MySQL 8 (keep MySQL running).
2. Eclipse: **File > Import > Maven > Existing Maven Projects**, pick this folder, Finish.
3. Open `src/main/resources/application.properties` and set `spring.datasource.password`.
4. Right-click `ProcurementApplication.java` > **Run As > Java Application**.
   (The database, tables and demo data are created automatically.)
5. Open http://localhost:8080  |  API docs: http://localhost:8080/swagger-ui.html

Demo logins (password `pass123`): alice@company.com (Employee), bob@company.com (Manager),
carol@company.com (Finance), dave@company.com (Admin)

**Upgrading from the Milestone 2 version?** Just run it. Old plain-text passwords are converted to BCrypt
automatically and the new tables are added. (If anything looks odd: `DROP DATABASE procurement_db;` and restart.)

Run the tests: right-click the project > **Run As > JUnit Test** (or `mvn test`).

## Run with Docker (deployment)
```
docker compose up --build
```
Starts MySQL and the app. Open http://localhost:8080. Change `JWT_SECRET` and the DB password in `docker-compose.yml` for real use.

## Milestone checklist
| Milestone | Delivered |
|---|---|
| 1 Setup and design | Spring Boot + Hibernate + MySQL, `database/schema.sql`, `docs/ARCHITECTURE.md` |
| 2 Workflow | Supplier module, requisition workflow, multi-level approval, workflow tests |
| 3 Purchase orders and reporting | PO lifecycle, delivery tracking, dashboard, Excel and PDF reports |
| 4 Security, integration, deployment | JWT login, BCrypt, role rules, audit log, Swagger, Dockerfile, tests, docs |

## Charts and reports
- Dashboard charts are drawn in `static/charts.js` (bar, line and doughnut, hover to see values). No internet or library needed.
- Three reports, each as Excel and PDF: purchase orders, requisitions, suppliers (pick one in the Dashboard drop-down).

## Email alerts
| Event | Who gets an email |
|---|---|
| Requisition submitted, or moved to the next level | The approvers of that level |
| Requisition approved or rejected | The requester (and Finance when it is ready for an order) |
| Purchase order sent | The requester and the supplier (with the item list) |
| Purchase order fully received | The requester |

By default `procurement.mail.enabled=false`: emails are printed in the Eclipse Console and saved in the Audit log as `EMAIL_SIMULATED`, so the demo needs no mail server.
To send real emails, set `procurement.mail.enabled=true` and fill the `spring.mail.*` lines in `application.properties` (Gmail needs an App password).
To test with your own inbox, change a demo user's email in MySQL, e.g. `UPDATE users SET email='you@gmail.com' WHERE name='Bob Manager';`

## Project structure
| Package | Job |
|---|---|
| `model` | Entities = database tables |
| `repository` | Database access (Spring Data writes the SQL) |
| `service` | Business rules: suppliers, workflow engine, purchase orders, dashboard, reports, audit |
| `controller` | REST endpoints |
| `security` | JWT creation and checking |
| `config` | Security rules, Swagger, demo data |
| `dto`, `exception` | Request shapes, clean error messages |
| `static/` | The web screens |
| `docs/` | Architecture and user guide |

## REST API (all need `Authorization: Bearer <token>` except login)
| Method | URL | Who | Purpose |
|---|---|---|---|
| POST | /api/auth/login | everyone | Returns token and user |
| GET | /api/suppliers?status=&search= | all | List suppliers |
| POST | /api/suppliers | all | Register supplier (PENDING) |
| PUT | /api/suppliers/{id}/status?value=APPROVED | Manager, Admin | Approve or block |
| PUT | /api/suppliers/{id}/rating?value=4.5 | Manager, Finance, Admin | Rating |
| POST | /api/requisitions | all | Create draft |
| POST | /api/requisitions/{id}/submit | requester | Send for approval |
| GET | /api/requisitions/mine, /pending | all | My list, approval inbox |
| POST | /api/requisitions/{id}/approve or /reject?comments= | by level role | Decide |
| GET | /api/purchase-orders?status= | all | List orders |
| GET | /api/purchase-orders/ready | Finance, Admin | Approved requisitions without order |
| POST | /api/purchase-orders | Finance, Admin | Create order |
| POST | /api/purchase-orders/{id}/send, /receive, /cancel | Finance, Admin | Order lifecycle |
| GET | /api/dashboard | all | Dashboard numbers |
| GET | /api/reports/{type}/excel and /pdf  (type = purchase-orders, requisitions, suppliers) | Manager, Finance, Admin | Reports |
| GET | /api/audit-logs | Admin | Audit trail |

## Demo script
1. Alice: register a supplier. Bob: approve it (Suppliers tab).
2. Alice: new requisition about Rs. 50,000, save, submit.
3. Bob: Approvals > approve. Carol: Approvals > approve.
4. Carol: Purchase orders > Create order > Send > View > receive goods in two parts.
5. Dashboard: show the charts, switch the report drop-down and download Excel and PDF. In Eclipse Console and Dave's Audit log, show the email alerts.
6. Dave: Audit log shows every step. Try Alice on `/api/audit-logs` in Swagger to show 403.
