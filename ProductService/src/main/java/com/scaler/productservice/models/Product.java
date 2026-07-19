package com.scaler.productservice.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Product extends BaseModel{
    private String title;
    private String description;
    private Double price;
    private String imageUrl;
    private Double averageRating;
    private Integer ratingCount;
    private int stockQuantity;
    private int lowStockThreshold;

    @ManyToOne(cascade = {CascadeType.PERSIST})
    private Category category;
}
