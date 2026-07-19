USE ProductService;

ALTER TABLE product ADD COLUMN average_rating DOUBLE NULL;
ALTER TABLE product ADD COLUMN rating_count INT DEFAULT 0;

CREATE TABLE review
(
    id              BIGINT AUTO_INCREMENT NOT NULL,
    created_at      datetime NULL,
    last_updated_at datetime NULL,
    is_deleted      BIT(1) NOT NULL,
    product_id      BIGINT NULL,
    rating          INT NOT NULL,
    review_text     VARCHAR(255) NULL,
    reviewer_name   VARCHAR(255) NULL,
    CONSTRAINT pk_review PRIMARY KEY (id)
);

ALTER TABLE review
    ADD CONSTRAINT FK_REVIEW_ON_PRODUCT FOREIGN KEY (product_id) REFERENCES product (id);
