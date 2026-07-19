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
