# ProductService — Inventory / Stock Management (design spec)

Date: 2026-07-19
Scope: ProductService only. Second enrichment feature (after Reviews & Ratings).
Same bar: compiles cleanly, matches the repo's informal style, no new infra.

## Motivation
Products currently carry no stock information, so the catalogue can't express
availability or flag items that need reordering. This adds a lightweight
inventory capability and an `in_stock` filter that plugs into the existing
Strategy/Factory filtering the repo already uses (per CLAUDE.md, new filters
should follow this pattern, not branch in the controller).

## What we build

### 1. Data model
Extend `Product` with two primitive fields (mirrors how `rating` is a plain
`int` on `Review`):
- `int stockQuantity`
- `int lowStockThreshold`

### 2. Flyway migration `V4__inventory_stock.sql`
- `ALTER TABLE product ADD COLUMN stock_quantity INT NOT NULL DEFAULT 0;`
- `ALTER TABLE product ADD COLUMN low_stock_threshold INT NOT NULL DEFAULT 0;`
- New file only; never edit V1–V3. `USE ProductService;` + snake_case, like the others.

### 3. `InStockFilter` (Strategy pattern)
- Implements the existing `Filter` interface
  (`apply(List<Product>, List<String> allowedValues)`).
- Returns products with `stockQuantity > 0`. `allowedValues` is ignored (kept to
  satisfy the interface, same as the other filters).
- Registered in `FilterFactory` under key `"in_stock"`.

### 4. `StockService`
- `adjustStock(Long productId, int delta) -> Product` — loads product (throws
  `ProductNotFound` if missing), computes `stockQuantity + delta`, rejects a
  result `< 0` with `IllegalArgumentException`, saves.
- `getLowStock() -> List<Product>` — products where `stockQuantity <= lowStockThreshold`.

### 5. Repository
- `ProductRepository.findLowStock()` via JPQL:
  `select p from Product p where p.stockQuantity <= p.lowStockThreshold`.

### 6. Endpoints (`StockController`, under `/products`)
- `PATCH /products/{id}/stock` — body `StockAdjustmentRequest { int delta }` →
  `StockResponse { productId, stockQuantity, lowStockThreshold }`.
- `GET /products/low-stock` → `List<StockResponse>`.
  (Literal path `/low-stock` resolves ahead of `ProductController`'s `/{id}`.)

### 7. Error handling
Reuse `ProductNotFound` + the `IllegalArgumentException` handler already added
to `ExceptionAdvices` in the previous feature.

### 8. Tests (compile + meaningful units, mocked repos)
- `StockService`: increase/decrease adjusts quantity; result `< 0` throws;
  unknown product throws `ProductNotFound`.
- `InStockFilter`: drops `stockQuantity == 0`, keeps `> 0`.
- `FilterFactory`: key `"in_stock"` returns an `InStockFilter`.

## Style rules
Same as the Reviews feature: Lombok getters/setters, `@JsonInclude(NON_NULL)` on
DTOs, static `fromProduct(...)` mapper, no Javadoc, no extra null-guards, terse.

## Out of scope (YAGNI)
No reservations/holds, no stock history/audit log, no auth on the endpoints, no
concurrency locking. Do not touch unrelated files.

## Report sync
After code lands, add an "Inventory / Stock" line to the ProductService feature
list and note the `stock_quantity`/`low_stock_threshold` columns + `V4`
migration + the `in_stock` filter. Do NOT touch author-identity fields.

## Verification bar
`cd ProductService && ./mvnw -q clean test` compiles; the new `StockService`,
`InStockFilter`, and `FilterFactory` tests pass. (Pre-existing
`ProductController*` env-var failures are unrelated and stay as-is.)
