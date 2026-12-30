package com.greenside.model;

import java.math.BigDecimal;
import java.sql.Timestamp;

/**
 * Represents a plant product stored in the MySQL products table.
 */
public class Product {

    private int id;
    private String mongoId;
    private String name;
    private BigDecimal price;
    private String image;
    private String description;
    private Timestamp createdAt;

    public Product() {
    }

    public Product(String name, BigDecimal price, String image, String description) {
        this.name = name;
        this.price = price;
        this.image = image;
        this.description = description;
    }

    public Product(int id, String mongoId, String name, BigDecimal price,
                   String image, String description, Timestamp createdAt) {
        this.id = id;
        this.mongoId = mongoId;
        this.name = name;
        this.price = price;
        this.image = image;
        this.description = description;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getMongoId() {
        return mongoId;
    }

    public void setMongoId(String mongoId) {
        this.mongoId = mongoId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
