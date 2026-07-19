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
