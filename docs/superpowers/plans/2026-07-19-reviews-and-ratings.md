# Product Reviews & Ratings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Reviews & Ratings subsystem to ProductService, wire the existing rating sorters to real data, and fix two pre-existing bugs — all matching the repo's existing informal code style.

**Architecture:** New `Review` JPA entity linked `@ManyToOne` to `Product`. `Product` gains two denormalized aggregate columns (`averageRating`, `ratingCount`) recomputed on each new review so the rating `Sorter`s read them without a join. New `ReviewService` + `ReviewController` expose create/list/summary endpoints. A Flyway `V3` migration adds the `review` table and the two product columns.

**Tech Stack:** Spring Boot 3.3.x, Spring Data JPA, Flyway, MySQL, Lombok, JUnit 5 + Mockito. JDK 21 (per `ProductService/pom.xml`).

## Global Constraints

- Work only inside `ProductService/`. Run all Maven from there: `cd ProductService`.
- JDK 21 — ensure `JAVA_HOME` points at a JDK 21 (`error: release version 21 not supported` means wrong JDK).
- `spring.jpa.hibernate.ddl-auto=validate` — the DB schema is authoritative; every new/changed entity field MUST have a matching column in the `V3` migration or the app fails to start. Hibernate's naming strategy converts camelCase → snake_case (e.g. `reviewText` → `review_text`, `averageRating` → `average_rating`).
- Never edit `V1__initial_schema.sql` or `V2__add_countofproducts.sql`. New migration is `V3__reviews_and_ratings.sql`.
- STYLE (must not look generated): mirror existing files — Lombok `@Getter/@Setter`, `@JsonInclude(JsonInclude.Include.NON_NULL)` on DTOs, static `fromX(...)` mappers like `GetProductResponse`. No Javadoc, no exhaustive null-guards, plain human naming. Keep it terse like `Product.java` / `ProductService`.
- Commit after each task with a `feat:`/`fix:`/`chore:` message.

---

### Task 1: Data layer — Product rating fields, Review entity, repository, V3 migration

**Files:**
- Modify: `ProductService/src/main/java/com/scaler/productservice/models/Product.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/models/Review.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/repositories/ReviewRepository.java`
- Create: `ProductService/src/main/resources/db/migration/V3__reviews_and_ratings.sql`

**Interfaces:**
- Produces: `Product.getAverageRating()/setAverageRating(Double)`, `Product.getRatingCount()/setRatingCount(Integer)`; `Review` with `getProduct/setProduct`, `getRating/setRating(int)`, `getReviewText/setReviewText`, `getReviewerName/setReviewerName`; `ReviewRepository.findByProduct_Id(Long)`.

- [ ] **Step 1: Add aggregate fields to `Product`**

Add these two fields to `Product` (below `imageUrl`, keep the existing `category` mapping):

```java
    private Double averageRating;
    private Integer ratingCount;
```

- [ ] **Step 2: Create the `Review` entity**

```java
package com.scaler.productservice.models;

import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
public class Review extends BaseModel {
    @ManyToOne
    private Product product;
    private int rating;
    private String reviewText;
    private String reviewerName;
}
```

- [ ] **Step 3: Create `ReviewRepository`**

```java
package com.scaler.productservice.repositories;

import com.scaler.productservice.models.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByProduct_Id(Long productId);
}
```

- [ ] **Step 4: Create the `V3` Flyway migration**

`ProductService/src/main/resources/db/migration/V3__reviews_and_ratings.sql`:

```sql
USE ProductService;

ALTER TABLE product ADD COLUMN average_rating DOUBLE NULL;
ALTER TABLE product ADD COLUMN rating_count INT DEFAULT 0;

CREATE TABLE review
(
    id              BIGINT AUTO_INCREMENT NOT NULL,
    created_at      datetime NULL,
    last_updated_at datetime NULL,
    is_deleted      BIT(1) NOT NULL,
    product_id      BIGINT NULL,
    rating          INT NOT NULL,
    review_text     VARCHAR(255) NULL,
    reviewer_name   VARCHAR(255) NULL,
    CONSTRAINT pk_review PRIMARY KEY (id)
);

ALTER TABLE review
    ADD CONSTRAINT FK_REVIEW_ON_PRODUCT FOREIGN KEY (product_id) REFERENCES product (id);
```

- [ ] **Step 5: Compile to verify the data layer builds**

Run: `cd ProductService && ./mvnw -q compile`
Expected: BUILD SUCCESS, no errors.

- [ ] **Step 6: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/models/Product.java \
        ProductService/src/main/java/com/scaler/productservice/models/Review.java \
        ProductService/src/main/java/com/scaler/productservice/repositories/ReviewRepository.java \
        ProductService/src/main/resources/db/migration/V3__reviews_and_ratings.sql
git commit -m "feat: add Review entity, product rating fields and V3 migration"
```

---

### Task 2: ReviewService (TDD)

**Files:**
- Create: `ProductService/src/main/java/com/scaler/productservice/services/ReviewService.java`
- Test: `ProductService/src/test/java/com/scaler/productservice/services/ReviewServiceTest.java`

**Interfaces:**
- Consumes: `ProductRepository.findById(Long)`, `ReviewRepository.save(...)`, `ReviewRepository.findByProduct_Id(Long)`, `Product.setAverageRating/setRatingCount`, `ProductNotFound`.
- Produces: `ReviewService.addReview(Long productId, int rating, String reviewText, String reviewerName) -> Review`, `getReviewsForProduct(Long) -> List<Review>`, `getRatingSummary(Long) -> double[]{average,count}` is NOT used — summary is built in the controller from the Product; expose `getRatedProduct(Long) -> Product` instead.

- [ ] **Step 1: Write the failing test**

`ReviewServiceTest.java`:

```java
package com.scaler.productservice.services;

import com.scaler.productservice.exceptions.ProductNotFound;
import com.scaler.productservice.models.Product;
import com.scaler.productservice.models.Review;
import com.scaler.productservice.repositories.ProductRepository;
import com.scaler.productservice.repositories.ReviewRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReviewServiceTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ReviewRepository reviewRepository = mock(ReviewRepository.class);
    private final ReviewService reviewService = new ReviewService(productRepository, reviewRepository);

    @Test
    void addingReviewsUpdatesAverageAndCount() {
        Product product = new Product();
        product.setId(1L);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(reviewRepository.save(any(Review.class))).thenAnswer(i -> i.getArgument(0));

        Review r1 = new Review(); r1.setRating(5); r1.setProduct(product);
        Review r2 = new Review(); r2.setRating(3); r2.setProduct(product);
        when(reviewRepository.findByProduct_Id(1L)).thenReturn(List.of(r1, r2));

        reviewService.addReview(1L, 4, "ok", "sam");

        assertEquals(4.0, product.getAverageRating());
        assertEquals(2, product.getRatingCount());
        verify(productRepository).save(product);
    }

    @Test
    void ratingOutOfRangeIsRejected() {
        Product product = new Product();
        product.setId(1L);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        assertThrows(IllegalArgumentException.class, () -> reviewService.addReview(1L, 6, "x", "sam"));
        assertThrows(IllegalArgumentException.class, () -> reviewService.addReview(1L, 0, "x", "sam"));
    }

    @Test
    void unknownProductThrows() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ProductNotFound.class, () -> reviewService.addReview(99L, 4, "x", "sam"));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd ProductService && ./mvnw -q test -Dtest=ReviewServiceTest`
Expected: FAIL / compile error — `ReviewService` does not exist yet.

- [ ] **Step 3: Write `ReviewService`**

Note: `ProductNotFound` is a checked exception in this repo. The test calls `addReview` without declaring throws, so `addReview` must NOT declare a checked throw — throw an unchecked one for the not-found case OR make `ProductNotFound` handling unchecked here. Check `exceptions/ProductNotFound.java`: if it `extends Exception`, wrap the not-found in a `ProductNotFound` only if the method signature allows; since the test expects `ProductNotFound`, declare `throws ProductNotFound` on `addReview` is impossible (lambda in test). Therefore: throw `ProductNotFound` and ensure it extends `RuntimeException`. FIRST read `ProductNotFound.java`; if it currently `extends Exception`, change it to `extends RuntimeException` (it is only thrown/caught internally and mapped by `ExceptionAdvices`, which catches `RuntimeException`). If it already extends `RuntimeException`, leave it.

```java
package com.scaler.productservice.services;

import com.scaler.productservice.exceptions.ProductNotFound;
import com.scaler.productservice.models.Product;
import com.scaler.productservice.models.Review;
import com.scaler.productservice.repositories.ProductRepository;
import com.scaler.productservice.repositories.ReviewRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReviewService {
    private ProductRepository productRepository;
    private ReviewRepository reviewRepository;

    public ReviewService(ProductRepository productRepository, ReviewRepository reviewRepository) {
        this.productRepository = productRepository;
        this.reviewRepository = reviewRepository;
    }

    public Review addReview(Long productId, int rating, String reviewText, String reviewerName) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFound("No product with id " + productId));

        Review review = new Review();
        review.setProduct(product);
        review.setRating(rating);
        review.setReviewText(reviewText);
        review.setReviewerName(reviewerName);
        reviewRepository.save(review);

        // recompute the rolled-up rating on the product
        List<Review> all = reviewRepository.findByProduct_Id(productId);
        int sum = 0;
        for (Review r : all) {
            sum += r.getRating();
        }
        double avg = all.isEmpty() ? 0 : (double) sum / all.size();
        product.setAverageRating(avg);
        product.setRatingCount(all.size());
        productRepository.save(product);

        return review;
    }

    public List<Review> getReviewsForProduct(Long productId) {
        return reviewRepository.findByProduct_Id(productId);
    }

    public Product getRatedProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFound("No product with id " + productId));
    }
}
```

Also confirm `ProductNotFound` has a `String` constructor. If not, read the file and use whatever constructor it exposes (or add a `public ProductNotFound(String msg){ super(msg); }`).

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd ProductService && ./mvnw -q test -Dtest=ReviewServiceTest`
Expected: PASS (3 tests).

- [ ] **Step 5: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/services/ReviewService.java \
        ProductService/src/test/java/com/scaler/productservice/services/ReviewServiceTest.java \
        ProductService/src/main/java/com/scaler/productservice/exceptions/ProductNotFound.java
git commit -m "feat: add ReviewService with rating aggregation"
```

---

### Task 3: DTOs + ReviewController

**Files:**
- Create: `ProductService/src/main/java/com/scaler/productservice/dtos/CreateReviewRequest.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/dtos/ReviewResponse.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/dtos/RatingSummaryResponse.java`
- Create: `ProductService/src/main/java/com/scaler/productservice/controllers/ReviewController.java`

**Interfaces:**
- Consumes: `ReviewService.addReview/getReviewsForProduct/getRatedProduct`.
- Produces: HTTP endpoints `POST /products/{id}/reviews`, `GET /products/{id}/reviews`, `GET /products/{id}/rating-summary`.

- [ ] **Step 1: `CreateReviewRequest`**

```java
package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateReviewRequest {
    private int rating;
    private String reviewText;
    private String reviewerName;
}
```

- [ ] **Step 2: `ReviewResponse`**

```java
package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scaler.productservice.models.Review;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReviewResponse {
    private Long id;
    private Long productId;
    private int rating;
    private String reviewText;
    private String reviewerName;

    public static ReviewResponse fromReview(Review review) {
        ReviewResponse response = new ReviewResponse();
        response.setId(review.getId());
        if (review.getProduct() != null) {
            response.setProductId(review.getProduct().getId());
        }
        response.setRating(review.getRating());
        response.setReviewText(review.getReviewText());
        response.setReviewerName(review.getReviewerName());
        return response;
    }
}
```

- [ ] **Step 3: `RatingSummaryResponse`**

```java
package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scaler.productservice.models.Product;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RatingSummaryResponse {
    private Long productId;
    private Double averageRating;
    private Integer ratingCount;

    public static RatingSummaryResponse fromProduct(Product product) {
        RatingSummaryResponse response = new RatingSummaryResponse();
        response.setProductId(product.getId());
        response.setAverageRating(product.getAverageRating());
        response.setRatingCount(product.getRatingCount());
        return response;
    }
}
```

- [ ] **Step 4: `ReviewController`**

```java
package com.scaler.productservice.controllers;

import com.scaler.productservice.dtos.CreateReviewRequest;
import com.scaler.productservice.dtos.RatingSummaryResponse;
import com.scaler.productservice.dtos.ReviewResponse;
import com.scaler.productservice.models.Review;
import com.scaler.productservice.services.ReviewService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/products")
public class ReviewController {
    private ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/{id}/reviews")
    public ReviewResponse addReview(@PathVariable("id") Long productId, @RequestBody CreateReviewRequest request) {
        Review review = reviewService.addReview(productId, request.getRating(), request.getReviewText(), request.getReviewerName());
        return ReviewResponse.fromReview(review);
    }

    @GetMapping("/{id}/reviews")
    public List<ReviewResponse> getReviews(@PathVariable("id") Long productId) {
        return reviewService.getReviewsForProduct(productId).stream()
                .map(ReviewResponse::fromReview)
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}/rating-summary")
    public RatingSummaryResponse getRatingSummary(@PathVariable("id") Long productId) {
        return RatingSummaryResponse.fromProduct(reviewService.getRatedProduct(productId));
    }
}
```

- [ ] **Step 5: Compile**

Run: `cd ProductService && ./mvnw -q compile`
Expected: BUILD SUCCESS.

- [ ] **Step 6: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/dtos/CreateReviewRequest.java \
        ProductService/src/main/java/com/scaler/productservice/dtos/ReviewResponse.java \
        ProductService/src/main/java/com/scaler/productservice/dtos/RatingSummaryResponse.java \
        ProductService/src/main/java/com/scaler/productservice/controllers/ReviewController.java
git commit -m "feat: add review endpoints (create, list, rating summary)"
```

---

### Task 4: Wire rating sorters to real data + fix SorterFactory bug (TDD)

**Files:**
- Modify: `ProductService/src/main/java/com/scaler/productservice/services/sortingService/RatingHighToLow.java`
- Modify: `ProductService/src/main/java/com/scaler/productservice/services/sortingService/RatingLowToHigh.java`
- Modify: `ProductService/src/main/java/com/scaler/productservice/services/sortingService/SorterFactory.java:12`
- Test: `ProductService/src/test/java/com/scaler/productservice/services/sortingService/RatingSorterTest.java`

**Interfaces:**
- Consumes: `Product.getAverageRating()`, `SortingCriteria`.
- Produces: working `RatingHighToLow` / `RatingLowToHigh` sorts; `SorterFactory.getSorterByCriteria(RATING_LOW_TO_HIGH)` returns a `RatingLowToHigh`.

- [ ] **Step 1: Write the failing test**

`RatingSorterTest.java`:

```java
package com.scaler.productservice.services.sortingService;

import com.scaler.productservice.dtos.search.SortingCriteria;
import com.scaler.productservice.models.Product;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RatingSorterTest {

    private Product product(double rating) {
        Product p = new Product();
        p.setAverageRating(rating);
        return p;
    }

    @Test
    void highToLowSortsDescending() {
        List<Product> sorted = new RatingHighToLow().sort(List.of(product(2.0), product(5.0), product(3.0)));
        assertEquals(5.0, sorted.get(0).getAverageRating());
        assertEquals(2.0, sorted.get(2).getAverageRating());
    }

    @Test
    void lowToHighSortsAscending() {
        List<Product> sorted = new RatingLowToHigh().sort(List.of(product(2.0), product(5.0), product(3.0)));
        assertEquals(2.0, sorted.get(0).getAverageRating());
        assertEquals(5.0, sorted.get(2).getAverageRating());
    }

    @Test
    void factoryMapsLowToHighToTheRightSorter() {
        assertInstanceOf(RatingLowToHigh.class, SorterFactory.getSorterByCriteria(SortingCriteria.RATING_LOW_TO_HIGH));
        assertInstanceOf(RatingHighToLow.class, SorterFactory.getSorterByCriteria(SortingCriteria.RATING_HIGH_TO_LOW));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd ProductService && ./mvnw -q test -Dtest=RatingSorterTest`
Expected: FAIL — sorters return empty lists, factory maps low-to-high to `RatingHighToLow`.

- [ ] **Step 3: Implement `RatingHighToLow`** (descending — note the `.reversed()`)

```java
package com.scaler.productservice.services.sortingService;

import com.scaler.productservice.models.Product;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class RatingHighToLow implements Sorter {
    @Override
    public List<Product> sort(List<Product> products) {
        return products.stream()
                .sorted(Comparator.comparingDouble((Product p) -> p.getAverageRating() == null ? 0 : p.getAverageRating()).reversed())
                .collect(Collectors.toList());
    }
}
```

- [ ] **Step 4: Implement `RatingLowToHigh`**

```java
package com.scaler.productservice.services.sortingService;

import com.scaler.productservice.models.Product;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class RatingLowToHigh implements Sorter {
    @Override
    public List<Product> sort(List<Product> products) {
        return products.stream()
                .sorted(Comparator.comparingDouble((Product p) -> p.getAverageRating() == null ? 0 : p.getAverageRating()))
                .collect(Collectors.toList());
    }
}
```

- [ ] **Step 5: Fix `SorterFactory` line 12**

Change the `RATING_LOW_TO_HIGH` case from `new RatingHighToLow()` to `new RatingLowToHigh()`:

```java
            case RATING_LOW_TO_HIGH -> new RatingLowToHigh();
            case RATING_HIGH_TO_LOW -> new RatingHighToLow();
```

- [ ] **Step 6: Run tests to verify they pass**

Run: `cd ProductService && ./mvnw -q test -Dtest=RatingSorterTest`
Expected: PASS (3 tests).

- [ ] **Step 7: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/services/sortingService/RatingHighToLow.java \
        ProductService/src/main/java/com/scaler/productservice/services/sortingService/RatingLowToHigh.java \
        ProductService/src/main/java/com/scaler/productservice/services/sortingService/SorterFactory.java \
        ProductService/src/test/java/com/scaler/productservice/services/sortingService/RatingSorterTest.java
git commit -m "fix: rating sorters now sort by real averageRating and factory maps low-to-high correctly"
```

---

### Task 5: Return the real message for bad-rating (ExceptionAdvices)

**Files:**
- Modify: `ProductService/src/main/java/com/scaler/productservice/advices/ExceptionAdvices.java`

**Interfaces:**
- Produces: `IllegalArgumentException` → HTTP body `{status: "ERROR", message: <the exception message>}`.

- [ ] **Step 1: Add a handler for `IllegalArgumentException`**

Add this method inside `ExceptionAdvices` (keep the existing `RuntimeException` handler as-is):

```java
    @ExceptionHandler(IllegalArgumentException.class)
    public ErrorResponse handleBadInput(IllegalArgumentException e){
        ErrorResponse err = new ErrorResponse();
        err.setStatus("ERROR");
        err.setMessage(e.getMessage());
        return err;
    }
```

Required import (add if missing): `import com.scaler.productservice.dtos.ErrorResponse;` — already imported.

- [ ] **Step 2: Compile**

Run: `cd ProductService && ./mvnw -q compile`
Expected: BUILD SUCCESS.

- [ ] **Step 3: Commit**

```bash
git add ProductService/src/main/java/com/scaler/productservice/advices/ExceptionAdvices.java
git commit -m "feat: surface validation message for bad review rating"
```

---

### Task 6: Full test run

- [ ] **Step 1: Run the whole ProductService test suite**

Run: `cd ProductService && ./mvnw -q clean test`
Expected: BUILD SUCCESS. If pre-existing unrelated tests fail (they may — this repo has rough tests), note which, confirm they failed *before* your changes too (via `git stash` + retest if unsure), and do NOT try to fix unrelated failures. The new `ReviewServiceTest` and `RatingSorterTest` MUST pass.

- [ ] **Step 2: Commit any nothing (no-op)** — skip if clean.

---

### Task 7: Scrub the original author's name (`GANESH` / `ganu`)

**Files:**
- Modify: `ProductService/src/main/java/com/scaler/productservice/controllers/ProductController.java:95`
- Search: entire repo (excluding `.git/` and the `.docx`).

- [ ] **Step 1: Replace the `GANESH` mapping name**

In `ProductController.java` line ~95, change:

```java
    @RequestMapping(name ="GANESH" , value = "")
```
to:
```java
    @RequestMapping(name ="customCatchAll" , value = "")
```

- [ ] **Step 2: Hunt for other leftovers**

Run:
```bash
cd /Users/mradul/Downloads/capstoneProjectZip
grep -rin -E "ganesh|ganu" . --include='*.*' 2>/dev/null | grep -v "/.git/" | grep -vi "\.docx"
```
Expected after Step 1: only hits are in `UserService`/`ProductService` `application.properties` as the sample DB password `Ganu@321$` / RDS host. Replace those password/host sample strings with neutral placeholders (e.g. `changeme` and a generic host) — they are commented-out sample values, safe to change. Report every file you touched.

- [ ] **Step 3: Compile ProductService again (the mapping change)**

Run: `cd ProductService && ./mvnw -q compile`
Expected: BUILD SUCCESS.

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "chore: remove leftover author-name identifiers"
```

---

### Task 8: Update the report (.docx) to match the new feature

**Files:**
- Modify: `Scaler_Project_Report_FINAL_updated.docx` (repo root, ~14k words, 11 images).

**Approach:** `python-docx` is NOT installed. Install it into a venv or user site: `pip3 install --user python-docx` (or `python3 -m pip install --user python-docx`). If install is blocked, fall back to editing `word/document.xml` inside the zip.

- [ ] **Step 1: Extract & read the report text** to locate: (a) the ProductService feature list, (b) the DB schema / migrations section, (c) any author/name/roll-number lines, (d) the tech/architecture section. Quote what you find back before editing.

- [ ] **Step 2: Make these edits (match the report's existing wording/voice, do not sound generated):**
  - Add "Product Reviews & Ratings" to the ProductService feature description — reviewers can post 1–5 star reviews per product; the service maintains a rolling average rating and review count used by the rating-based sort.
  - In the schema/migration section, mention the `review` table (FK to `product`) and the new `average_rating` / `rating_count` columns added via Flyway migration `V3__reviews_and_ratings.sql`.
  - Note that rating-based sorting is now backed by real review data.
  - If any author name / roll number found in Step 1 is not the submitter's, flag it to the user (do NOT silently swap identity in the report — ask).

- [ ] **Step 3: Save the .docx (repack the zip if you edited XML) and confirm it still opens** (`python3 -c "import docx; docx.Document('Scaler_Project_Report_FINAL_updated.docx'); print('ok')"` if python-docx installed).

- [ ] **Step 4: Commit**

```bash
git add Scaler_Project_Report_FINAL_updated.docx
git commit -m "docs: document Reviews & Ratings feature in project report"
```

---

## Notes for the executor
- If any assumed file (`ProductNotFound`, `ExceptionAdvices`) differs from what this plan states, READ it and adapt — the plan's job is intent + shape, the repo is the source of truth.
- Do not "tidy up" unrelated files. Stay in scope.
- Keep the informal style. This should read like the same student kept building, not like a different, tidier author showed up.
