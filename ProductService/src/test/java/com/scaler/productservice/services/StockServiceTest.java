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
