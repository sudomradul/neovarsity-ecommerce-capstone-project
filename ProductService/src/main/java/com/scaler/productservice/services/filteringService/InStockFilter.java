package com.scaler.productservice.services.filteringService;

import com.scaler.productservice.models.Product;

import java.util.ArrayList;
import java.util.List;

public class InStockFilter implements Filter {
    @Override
    public List<Product> apply(List<Product> products, List<String> allowedValues) {
        List<Product> ans = new ArrayList<>();
        for (Product product : products) {
            if (product.getStockQuantity() > 0) {
                ans.add(product);
            }
        }
        return ans;
    }
}
