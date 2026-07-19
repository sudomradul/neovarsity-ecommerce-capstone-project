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
