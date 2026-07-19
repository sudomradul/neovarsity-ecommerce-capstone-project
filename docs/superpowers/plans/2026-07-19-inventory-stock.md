# Inventory / Stock Management Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add stock/inventory to ProductService: stock fields on `Product`, an `in_stock` Strategy filter, stock-adjust + low-stock endpoints — matching the repo's informal style.

**Architecture:** Two primitive stock columns on `Product` (via Flyway `V4`). A `StockService` adjusts stock and lists low-stock items; a `StockController` exposes `PATCH /products/{id}/stock` and `GET /products/low-stock`. An `InStockFilter` implements the existing `Filter` interface and registers in `FilterFactory` under key `"in_stock"`.

**Tech Stack:** Spring Boot 3.3.x, Spring Data JPA, Flyway, MySQL, Lombok, JUnit 5 + Mockito. JDK 21.

## Global Constraints

- Work only inside `ProductService/`. All Maven from there. JDK 21 is at `/opt/homebrew/opt/openjdk@21` — `export JAVA_HOME=/opt/homebrew/opt/openjdk@21` before `./mvnw`.
- `ddl-auto=validate`: every new entity field needs a matching column in `V4`. Naming strategy: `stockQuantity` → `stock_quantity`, `lowStockThreshold` → `low_stock_threshold`.
- Never edit `V1`/`V2`/`V3` migrations. New file is `V4__inventory_stock.sql`.
- STYLE: informal, like `Review`/`ReviewService`. Lombok `@Getter/@Setter`, `@JsonInclude(NON_NULL)` on DTOs, static `fromProduct` mapper, no Javadoc, no extra null-guards.
- `ProductNotFound` already `extends RuntimeException` with a `String` constructor (changed in the previous feature). `ExceptionAdvices` already has an `IllegalArgumentException` handler. Reuse both.
- Commit after each task with the given message.

---

### Task 1: Stock fields + V4 migration + low-stock query

**Files:**
- Modify: `ProductService/src/main/java/com/scaler/productservice/models/Product.java`
- Modify: `ProductService/src/main/java/com/scaler/productservice/repositories/ProductRepository.java`
- Create: `ProductService/src/main/resources/db/migration/V4__inventory_stock.sql`

**Interfaces:**
- Produces: `Product.getStockQuantity()/setStockQuantity(int)`, `Product.getLowStockThreshold()/setLowStockThreshold(int)`; `ProductRepository.findLowStock() -> List<Product>`.

- [ ] **Step 1: Add stock fields to `Product`**

Add below the `averageRating`/`ratingCount` fields (keep everything else):

```java
    private int stockQuantity;
    private int lowStockThreshold;
```

- [ ] **Step 2: Add the low-stock query to `ProductRepository`**

Add this method inside the interface (and ensure `import org.springframework.data.jpa.repository.Query;` is present — it already is):

```java
    @Query("select p from Product p where p.stockQuantity <= p.lowStockThreshold")
    List<Product> findLowStock();
```

- [ ] **Step 3: Create `V4__inventory_stock.sql`**

`ProductService/src/main/resources/db/migration/V4__inventory_stock.sql`:

```sql
USE ProductService;

ALTER TABLE product ADD COLUMN stock_quantity INT NOT NULL DEFAULT 0;
ALTER TABLE product ADD COLUMN low_stock_threshold INT NOT NULL DEFAULT 0;
```

- [ ] **Step 4: Compile**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q compile`
Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/models/Product.java \
        ProductService/src/main/java/com/scaler/productservice/repositories/ProductRepository.java \
        ProductService/src/main/resources/db/migration/V4__inventory_stock.sql
git commit -m "feat: add stock fields, V4 migration and low-stock query"
```

---

### Task 2: InStockFilter + FilterFactory registration (TDD)

**Files:**
- Create: `ProductService/src/main/java/com/scaler/productservice/services/filteringService/InStockFilter.java`
- Modify: `ProductService/src/main/java/com/scaler/productservice/services/filteringService/FilterFactory.java`
- Test: `ProductService/src/test/java/com/scaler/productservice/services/filteringService/InStockFilterTest.java`

**Interfaces:**
- Consumes: `Filter.apply(List<Product>, List<String>)`, `Product.getStockQuantity()`.
- Produces: `InStockFilter`; `FilterFactory.getFilterFromKey("in_stock")` returns an `InStockFilter`.

- [ ] **Step 1: Write the failing test**

`InStockFilterTest.java`:

```java
package com.scaler.productservice.services.filteringService;

import com.scaler.productservice.models.Product;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InStockFilterTest {

    private Product product(int stock) {
        Product p = new Product();
        p.setStockQuantity(stock);
        return p;
    }

    @Test
    void keepsOnlyInStockProducts() {
        List<Product> result = new InStockFilter().apply(
                List.of(product(0), product(5), product(0), product(2)), List.of());
        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(p -> p.getStockQuantity() > 0));
    }

    @Test
    void factoryReturnsInStockFilterForKey() {
        assertInstanceOf(InStockFilter.class, FilterFactory.getFilterFromKey("in_stock"));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q test -Dtest=InStockFilterTest`
Expected: FAIL — `InStockFilter` does not exist / factory has no `in_stock` case.

- [ ] **Step 3: Create `InStockFilter`**

```java
package com.scaler.productservice.services.filteringService;

import com.scaler.productservice.models.Product;

import java.util.ArrayList;
import java.util.List;

public class InStockFilter implements Filter {
    @Override
    public List<Product> apply(List<Product> products, List<String> allowedValues) {
        List<Product> ans = new ArrayList<>();
        for (Product product : products) {
            if (product.getStockQuantity() > 0) {
                ans.add(product);
            }
        }
        return ans;
    }
}
```

- [ ] **Step 4: Register in `FilterFactory`**

Add the `in_stock` case to the switch (keep existing cases):

```java
        return switch(key) {
            case "ram" -> new RamFilter();
            case "brand" -> new BrandFilter();
            case "in_stock" -> new InStockFilter();
            case null, default ->  null;
        };
```

- [ ] **Step 5: Run tests to verify they pass**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q test -Dtest=InStockFilterTest`
Expected: PASS (2 tests).

- [ ] **Step 6: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/services/filteringService/InStockFilter.java \
        ProductService/src/main/java/com/scaler/productservice/services/filteringService/FilterFactory.java \
        ProductService/src/test/java/com/scaler/productservice/services/filteringService/InStockFilterTest.java
git commit -m "feat: add in_stock filter via FilterFactory"
```

---

### Task 3: StockService (TDD)

**Files:**
- Create: `ProductService/src/main/java/com/scaler/productservice/services/StockService.java`
- Test: `ProductService/src/test/java/com/scaler/productservice/services/StockServiceTest.java`

**Interfaces:**
- Consumes: `ProductRepository.findById(Long)`, `ProductRepository.save(Product)`, `ProductRepository.findLowStock()`, `ProductNotFound`.
- Produces: `StockService.adjustStock(Long productId, int delta) -> Product`, `getLowStock() -> List<Product>`.

- [ ] **Step 1: Write the failing test**

`StockServiceTest.java`:

```java
package com.scaler.productservice.services;

import com.scaler.productservice.exceptions.ProductNotFound;
import com.scaler.productservice.models.Product;
import com.scaler.productservice.repositories.ProductRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StockServiceTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final StockService stockService = new StockService(productRepository);

    private Product stocked(int qty) {
        Product p = new Product();
        p.setId(1L);
        p.setStockQuantity(qty);
        return p;
    }

    @Test
    void adjustAddsAndSubtracts() {
        Product p = stocked(10);
        when(productRepository.findById(1L)).thenReturn(Optional.of(p));
        when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(13, stockService.adjustStock(1L, 3).getStockQuantity());
        assertEquals(9, stockService.adjustStock(1L, -4).getStockQuantity());
    }

    @Test
    void cannotGoNegative() {
        Product p = stocked(2);
        when(productRepository.findById(1L)).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class, () -> stockService.adjustStock(1L, -5));
    }

    @Test
    void unknownProductThrows() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ProductNotFound.class, () -> stockService.adjustStock(99L, 1));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q test -Dtest=StockServiceTest`
Expected: FAIL — `StockService` does not exist.

- [ ] **Step 3: Write `StockService`**

```java
package com.scaler.productservice.services;

import com.scaler.productservice.exceptions.ProductNotFound;
import com.scaler.productservice.models.Product;
import com.scaler.productservice.repositories.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class StockService {
    private ProductRepository productRepository;

    public StockService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product adjustStock(Long productId, int delta) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFound("No product with id " + productId));

        int updated = product.getStockQuantity() + delta;
        if (updated < 0) {
            throw new IllegalArgumentException("Stock cannot go below zero");
        }
        product.setStockQuantity(updated);
        return productRepository.save(product);
    }

    public List<Product> getLowStock() {
        return productRepository.findLowStock();
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q test -Dtest=StockServiceTest`
Expected: PASS (3 tests).

- [ ] **Step 5: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/services/StockService.java \
        ProductService/src/test/java/com/scaler/productservice/services/StockServiceTest.java
git commit -m "feat: add StockService for stock adjustment and low-stock listing"
```

---

### Task 4: DTOs + StockController

**Files:**
- Create: `ProductService/src/main/java/com/scaler/productservice/dtos/StockAdjustmentRequest.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/dtos/StockResponse.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/controllers/StockController.java`

**Interfaces:**
- Consumes: `StockService.adjustStock`, `StockService.getLowStock`.
- Produces: `PATCH /products/{id}/stock`, `GET /products/low-stock`.

- [ ] **Step 1: `StockAdjustmentRequest`**

```java
package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockAdjustmentRequest {
    private int delta;
}
```

- [ ] **Step 2: `StockResponse`**

```java
package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scaler.productservice.models.Product;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockResponse {
    private Long productId;
    private int stockQuantity;
    private int lowStockThreshold;

    public static StockResponse fromProduct(Product product) {
        StockResponse response = new StockResponse();
        response.setProductId(product.getId());
        response.setStockQuantity(product.getStockQuantity());
        response.setLowStockThreshold(product.getLowStockThreshold());
        return response;
    }
}
```

- [ ] **Step 3: `StockController`**

```java
package com.scaler.productservice.controllers;

import com.scaler.productservice.dtos.StockAdjustmentRequest;
import com.scaler.productservice.dtos.StockResponse;
import com.scaler.productservice.services.StockService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/products")
public class StockController {
    private StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @PatchMapping("/{id}/stock")
    public StockResponse adjustStock(@PathVariable("id") Long productId, @RequestBody StockAdjustmentRequest request) {
        return StockResponse.fromProduct(stockService.adjustStock(productId, request.getDelta()));
    }

    @GetMapping("/low-stock")
    public List<StockResponse> lowStock() {
        return stockService.getLowStock().stream()
                .map(StockResponse::fromProduct)
                .collect(Collectors.toList());
    }
}
```

- [ ] **Step 4: Compile**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q compile`
Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/dtos/StockAdjustmentRequest.java \
        ProductService/src/main/java/com/scaler/productservice/dtos/StockResponse.java \
        ProductService/src/main/java/com/scaler/productservice/controllers/StockController.java
git commit -m "feat: add stock-adjust and low-stock endpoints"
```

---

### Task 5: Full test run

- [ ] **Step 1: Run the full suite**

Run: `cd ProductService && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 && ./mvnw -q clean test`
Expected: the new `InStockFilterTest` (2), `StockServiceTest` (3) pass, plus the previous feature's `ReviewServiceTest` (3) and `RatingSorterTest` (3). The only failures are the pre-existing `ProductControllerTest` + `ProductControllerMVCTest` env-var errors (`Could not resolve placeholder 'SERVER_PORT'`) — leave them alone. Do NOT try to fix unrelated failures.

- [ ] **Step 2: No commit** (verification only).

---

### Task 6: Update the report (.docx) — feature description only

**Files:**
- Modify: `Scaler_Project_Report_FINAL_updated.docx` (repo root).

**Approach:** `python-docx` is not on system python; install into a venv (`python3 -m venv /tmp/docxvenv && /tmp/docxvenv/bin/pip install python-docx`) or edit `word/document.xml` in the zip directly.

- [ ] **Step 1: Read the ProductService feature section and schema section** (same places the Reviews feature edited).

- [ ] **Step 2: Make these edits, matching the report's existing voice:**
  - Add an "Inventory / Stock" entry to the ProductService feature list / feature table: products track `stockQuantity` and `lowStockThreshold`; stock is adjusted via `PATCH /products/{id}/stock`, low-stock items are listed via `GET /products/low-stock`, and an `in_stock` filter (registered in `FilterFactory`) excludes out-of-stock products from search.
  - In the schema section, note the `stock_quantity` and `low_stock_threshold` columns on `product`, added via Flyway `V4__inventory_stock.sql`.

- [ ] **Step 3: DO NOT touch any author-identity field** (name, email, roll number, GitHub). Feature/schema text only. If anything forces an identity decision, stop and report it.

- [ ] **Step 4: Verify the file still opens** (re-open via python-docx or `unzip -t`), then commit:

```bash
git add Scaler_Project_Report_FINAL_updated.docx
git commit -m "docs: document Inventory / Stock feature in project report"
```

---

## Notes for the executor
- Repo is the source of truth; if a referenced file differs from this plan, read it and adapt.
- Stay in scope — no unrelated tidying.
- Keep the informal style; this must read like the same author continued.
