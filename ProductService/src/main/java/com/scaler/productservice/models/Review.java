package com.scaler.productservice.models;

import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
public class Review extends BaseModel {
    @ManyToOne
    private Product product;
    private int rating;
    private String reviewText;
    private String reviewerName;
}
