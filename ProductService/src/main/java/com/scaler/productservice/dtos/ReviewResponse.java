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
