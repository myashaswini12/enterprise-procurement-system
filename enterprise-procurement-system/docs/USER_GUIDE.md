# User guide

Open http://localhost:8080 and sign in. Demo password for every account: `pass123`.

| Account | Role |
|---|---|
| alice@company.com | Employee |
| bob@company.com | Manager (Engineering) |
| carol@company.com | Finance |
| dave@company.com | Admin |

## 1. Raise a requisition (Employee)
1. New requisition: enter title, category, items with quantity and price. Save as draft.
2. My requisitions: click **Submit for approval**.

## 2. Approve (Manager, Finance, Admin)
Approvals tab shows only requests waiting for your role. Click **Approve** or **Reject** and add a comment.
Up to Rs. 10,000 = Manager. Above that Finance also approves. Above Rs. 1,00,000 Admin too.

## 3. Suppliers
Anyone can register a supplier (status PENDING). A Manager or Admin approves, blocks, or rates it.
Only APPROVED suppliers can be used on orders.

## 4. Purchase orders (Finance, Admin)
1. Purchase orders tab: approved requisitions appear in the top table. Click **Create order**, pick a supplier and delivery date.
2. **Send** the order to the supplier.
3. Open **View** and record goods as they arrive. The progress bar grows; at 100% the order is COMPLETED.
4. An order with nothing received can be **Cancelled**.

## 5. Dashboard and reports
Dashboard shows spend, status counts, charts, supplier performance and insights.
Manager, Finance and Admin can download the Excel and PDF reports.

## 6. Audit log (Admin)
Lists who did what and when: logins, approvals, order changes, report downloads.
