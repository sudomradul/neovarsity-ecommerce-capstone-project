package com.scaler.productservice.services.filteringService;

import com.scaler.productservice.models.Product;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InStockFilterTest {

    private Product product(int stock) {
        Product p = new Product();
        p.setStockQuantity(stock);
        return p;
    }

    @Test
    void keepsOnlyInStockProducts() {
        List<Product> result = new InStockFilter().apply(
                List.of(product(0), product(5), product(0), product(2)), List.of());
        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(p -> p.getStockQuantity() > 0));
    }

    @Test
    void factoryReturnsInStockFilterForKey() {
        assertInstanceOf(InStockFilter.class, FilterFactory.getFilterFromKey("in_stock"));
    }
}
