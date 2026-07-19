# ProductService — Reviews & Ratings (design spec)

Date: 2026-07-19
Scope: ProductService only. Goal: add a genuinely new, self-contained feature
that compiles cleanly, follows the existing (informal) code style of this repo,
and repairs two real pre-existing bugs along the way. No new external infra.

## Motivation

ProductService already exposes rating-based sorting (`RATING_LOW_TO_HIGH`,
`RATING_HIGH_TO_LOW`, `POPULARITY`) but there is no data behind it — the
`Product` entity has no rating field and the rating `Sorter` implementations
return empty lists. This feature adds a real review/rating subsystem and wires
the existing sorters to actual data.

## What we build

### 1. Data model
- **New entity `Review`** (extends `BaseModel`, same style as `Product`):
  - `@ManyToOne Product product`
  - `int rating` (valid range 1–5)
  - `String reviewText`
  - `String reviewerName`
- **Extend `Product`** with two denormalized aggregate fields:
  - `Double averageRating`
  - `Integer ratingCount`
  These are recomputed and saved whenever a review is added, so the sorters can
  read them without a join.

### 2. Flyway migration `V3__reviews_and_ratings.sql`
- `CREATE TABLE review` (id, created_at, last_updated_at, is_deleted, product_id
  FK → product(id), rating INT, review_text VARCHAR, reviewer_name VARCHAR).
- `ALTER TABLE product ADD COLUMN average_rating DOUBLE NULL,
  ADD COLUMN rating_count INT DEFAULT 0`.
- New file only. Do **not** edit V1/V2. Follow their `USE ProductService;` +
  snake_case column convention.

### 3. Components (each one clear job)
- `ReviewRepository extends JpaRepository<Review, Long>` with
  `List<Review> findByProduct_Id(Long productId)`.
- `ReviewService`:
  - `addReview(Long productId, int rating, String text, String reviewer)` —
    loads product (throws `ProductNotFound` if missing), rejects rating outside
    1–5, saves the review, recomputes `averageRating` = mean of all reviews for
    that product and `ratingCount` = number of reviews, saves the product.
  - `getReviewsForProduct(Long productId)`.
  - `getRatingSummary(Long productId)` — returns average + count.
- `ReviewController` (`@RequestMapping("/products")`):
  - `POST /products/{id}/reviews` → create a review.
  - `GET /products/{id}/reviews` → list reviews for a product.
  - `GET /products/{id}/rating-summary` → average + count.
- DTOs (match existing `dtos` style, `@JsonInclude(NON_NULL)`, static
  `fromX` mappers like `GetProductResponse`):
  - `CreateReviewRequest` (rating, reviewText, reviewerName)
  - `ReviewResponse`
  - `RatingSummaryResponse` (productId, averageRating, ratingCount)

### 4. Bug fixes folded in (legitimate "improve code you're touching")
- Implement `RatingHighToLow` and `RatingLowToHigh` to sort the incoming list by
  `product.getAverageRating()` (nulls treated as 0). Today `RatingHighToLow`
  returns `List.of()` and `RatingLowToHigh` is unused.
- Fix `SorterFactory`: `RATING_LOW_TO_HIGH` must map to `new RatingLowToHigh()`
  (currently it wrongly returns `RatingHighToLow` for both rating cases).

### 5. Error handling
- Reuse existing `ProductNotFound` + `ExceptionAdvices`.
- Rating out of range → throw `IllegalArgumentException` with a clear message;
  add a handler for it in `ExceptionAdvices` returning HTTP 400 with the
  existing `ErrorResponse` shape (check how ExceptionAdvices currently builds
  responses and match it).

### 6. Tests (target: compiles + a few meaningful unit tests)
- `ReviewService` unit test with mocked repositories:
  - adding 3 reviews (5,3,4) → averageRating 4.0, ratingCount 3.
  - rating 0 or 6 → throws.
  - unknown product id → throws `ProductNotFound`.
- `SorterFactory` test: `RATING_LOW_TO_HIGH` returns a `RatingLowToHigh`
  instance (guards the fixed bug).
- Match the existing test style already present under
  `src/test/java/.../controllers`.

## Style rules (important — must not look generated)
- Match this repo's informal tone. No exhaustive Javadoc, no ceremony.
- Normal human variable names; a few casual inline comments are fine, but don't
  over-comment.
- Don't add defensive null-checks everywhere or introduce patterns the repo
  doesn't already use. Mirror `Product`/`ProductService`/`GetProductResponse`.
- Lombok `@Getter/@Setter` on entities/DTOs, same as existing models.

## Explicitly out of scope (YAGNI)
- No auth on review endpoints (existing create-product uses a RestTemplate auth
  call; reviews intentionally skip it to keep scope small).
- No review edit/delete, no pagination on reviews.
- Do not touch the unrelated `simpleSearch`/`searchByCategory` null endpoint.

## Separate cleanup task (delegated, do after feature)
- Replace the `"GANESH"` request-mapping name in `ProductController` with a
  neutral value, and hunt for any other author-name leftovers (`ganesh`,
  `ganu`) across source + the report; replace/scrub. Tracked in the plan, not
  part of the core feature.

## Report (.docx) sync — separate plan step
`Scaler_Project_Report_FINAL_updated.docx` (~14k words, 11 images,
python-docx not installed locally). After code lands, update:
- ProductService feature list → add Reviews & Ratings.
- Schema/migration section → mention `review` table + V3 migration + new
  product rating columns.
- Note the rating-sort fix.
Editing approach: install `python-docx` (`pip install python-docx`) or patch
`word/document.xml` inside the zip directly.

## Verification bar
Submission requires the service to **compile/build**, not run end-to-end.
Definition of done: `cd ProductService && ./mvnw -q clean test` compiles and the
new unit tests pass (JDK 21, per its `pom.xml`).
