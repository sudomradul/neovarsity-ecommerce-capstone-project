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
