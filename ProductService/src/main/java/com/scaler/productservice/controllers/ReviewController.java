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
