package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scaler.productservice.models.Product;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RatingSummaryResponse {
    private Long productId;
    private Double averageRating;
    private Integer ratingCount;

    public static RatingSummaryResponse fromProduct(Product product) {
        RatingSummaryResponse response = new RatingSummaryResponse();
        response.setProductId(product.getId());
        response.setAverageRating(product.getAverageRating());
        response.setRatingCount(product.getRatingCount());
        return response;
    }
}
