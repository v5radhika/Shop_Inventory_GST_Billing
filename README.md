# Shop Inventory & GST Billing API

Backend for a small retail shop that tracks stock and writes GST bills by hand. The owner adds
products and records supplier purchases, cashiers ring up sales that produce GST invoices (JSON and
PDF), stock updates automatically, and the owner sees sales, GST collected and profit.

**Stack:** Java 17, Spring Boot 3.3, Spring Security (JWT), Spring Data JPA / Hibernate, PostgreSQL,
Flyway, OpenPDF, springdoc OpenAPI (Swagger), JUnit 5, Mockito, Docker, GitHub Actions.

## Run it

```bash
docker compose up --build
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health
- Owner account (from env): `owner@shop.local` / `Owner@12345`
  (change `OWNER_EMAIL`, `OWNER_PASSWORD`, and set a real `JWT_SECRET` in production).
- Compose starts with the `demo` profile, which loads 8 sample products. For an empty shop run with
  `SPRING_PROFILES_ACTIVE=` (blank).

Without Docker: start PostgreSQL (database, user and password all `shop`), then `mvn spring-boot:run`
(add `-Dspring-boot.run.profiles=demo` for sample data). Run the tests with `mvn verify`.

## Roles

| Role | Can do |
|---|---|
| OWNER | Everything: products, purchases, stock adjustments, ledger, reports, create cashiers, sell |
| CASHIER | Search products, create sales, view sales and invoices |

## API overview

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | public | Log in, returns JWT |
| POST | `/api/users/cashiers` | OWNER | Create a cashier account |
| GET | `/api/products?q=&page=&size=` | any | Search products by name or SKU |
| GET | `/api/products/low-stock` | any | Products at or below reorder level |
| POST / PUT | `/api/products`, `/api/products/{id}` | OWNER | Create / update a product |
| POST | `/api/products/{id}/adjust` | OWNER | Manual stock correction with a reason |
| GET | `/api/products/{id}/movements` | OWNER | Stock ledger (latest 50) |
| POST | `/api/purchases` | OWNER | Receive stock from a supplier |
| POST | `/api/sales` | any | Create a sale and GST invoice (`Idempotency-Key` header supported) |
| GET | `/api/sales/{id}` | any | Sale as JSON |
| GET | `/api/sales/{id}/invoice.pdf` | any | Printable tax invoice |
| GET | `/api/reports/sales?from=&to=` | OWNER | Sales, GST, cost, profit, top 5 products |

### Quick walkthrough

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"owner@shop.local","password":"Owner@12345"}' | jq -r .token)

# Receive 20 more units of product 3 from a supplier
curl -X POST localhost:8080/api/purchases -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"supplier":"ABC Traders","items":[{"productId":3,"quantity":20,"unitCost":28.50}]}'

# Ring up a sale (safe to retry thanks to the Idempotency-Key)
curl -X POST localhost:8080/api/sales -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: bill-2026-12-20-0001' \
  -d '{"customerName":"Asha","items":[{"productId":3,"quantity":3},{"productId":1,"quantity":1}]}'

# Download the invoice, then see today's report
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/sales/1/invoice.pdf -o invoice.pdf
curl -H "Authorization: Bearer $TOKEN" "localhost:8080/api/reports/sales?from=2026-12-20&to=2026-12-20"
```

Selling more than the available stock returns `409 Conflict` with the available and requested quantities.

## Design decisions

**Stock is a ledger plus a cached balance.** `products.stock_qty` is fast to read, and every change to it
writes one row to `stock_movements` (PURCHASE, SALE or ADJUSTMENT) in the same transaction, so stock can
always be audited and rebuilt.

**Overselling is prevented in layers.**
1. A checkout locks all product rows it needs (`SELECT ... FOR UPDATE`) *before* checking stock, so two
   cashiers selling the last item cannot both succeed.
2. Rows are always locked in id order, so two checkouts that share products cannot deadlock.
3. The database has `CHECK (stock_qty >= 0)` as the last line of defence.

**Money is `BigDecimal`, never `double`.** `GstCalculator` rounds HALF_UP to 2 places and splits GST into
CGST and SGST so that `cgst + sgst` always equals the line's total GST exactly, even with odd paise.
Prices are tax-exclusive and sales are treated as intra-state.

**Invoices are immutable snapshots.** Each sale line copies unit price, cost and GST rate, so changing a
product later never alters an old invoice, and profit stays correct.

**Idempotent checkout.** A client-sent `Idempotency-Key` makes retries (network timeouts, double clicks)
return the original sale instead of creating a second one; a unique constraint backs this up.

**Weighted-average cost.** Receiving a purchase recalculates the product's cost price from existing stock
value plus the new batch, which feeds the profit report.

**Low-stock alerts run after commit.** A `@TransactionalEventListener(AFTER_COMMIT)` handles the event, so a
rolled-back sale never raises an alert. It currently logs; plug in email, SMS or WhatsApp there.

**Gapless-enough invoice numbers.** `INV-000001` style numbers come from a database sequence, which is safe
under concurrency. (A rolled-back sale can leave a gap; strict gapless numbering would need a different design.)

## Project layout

```
src/main/java/com/radhika/shop
  config/       security, OpenAPI, properties, owner bootstrap, demo data
  security/     JWT service, filter, user details
  domain/       JPA entities and enums
  repository/   Spring Data repositories (including the row-locking queries)
  service/      checkout, purchases, products, GST maths, reports, PDF invoice
  event/        low-stock event and listener
  web/          REST controllers and error handler
  dto/          request and response records
src/main/resources/db/migration   Flyway SQL
```

## Roadmap

- Testcontainers integration test: many threads buy the last unit at once, exactly one succeeds
- Sale returns and credit notes
- Inter-state sales with IGST, HSN codes on invoices
- Barcode lookup endpoint, Redis cache for product search
