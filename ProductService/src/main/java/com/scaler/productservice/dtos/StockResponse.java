package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scaler.productservice.models.Product;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockResponse {
    private Long productId;
    private int stockQuantity;
    private int lowStockThreshold;

    public static StockResponse fromProduct(Product product) {
        StockResponse response = new StockResponse();
        response.setProductId(product.getId());
        response.setStockQuantity(product.getStockQuantity());
        response.setLowStockThreshold(product.getLowStockThreshold());
        return response;
    }
}
