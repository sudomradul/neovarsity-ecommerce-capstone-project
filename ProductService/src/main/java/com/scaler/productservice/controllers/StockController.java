package com.scaler.productservice.controllers;

import com.scaler.productservice.dtos.StockAdjustmentRequest;
import com.scaler.productservice.dtos.StockResponse;
import com.scaler.productservice.services.StockService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/products")
public class StockController {
    private StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @PatchMapping("/{id}/stock")
    public StockResponse adjustStock(@PathVariable("id") Long productId, @RequestBody StockAdjustmentRequest request) {
        return StockResponse.fromProduct(stockService.adjustStock(productId, request.getDelta()));
    }

    @GetMapping("/low-stock")
    public List<StockResponse> lowStock() {
        return stockService.getLowStock().stream()
                .map(StockResponse::fromProduct)
                .collect(Collectors.toList());
    }
}
