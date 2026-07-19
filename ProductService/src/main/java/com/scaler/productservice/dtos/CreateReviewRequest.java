package com.scaler.productservice.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CreateReviewRequest {
    private int rating;
    private String reviewText;
    private String reviewerName;
}
