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
