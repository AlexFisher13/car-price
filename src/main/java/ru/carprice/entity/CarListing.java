package ru.carprice.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "car_listings",
    indexes = {
        @Index(name = "idx_brand_model", columnList = "brand_slug, model"),
        @Index(name = "idx_year", columnList = "year")
    }
)
public class CarListing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "brand_slug", nullable = false)
    private String brandSlug;

    @Column(name = "brand_name")
    private String brandName;

    @Column(nullable = false)
    private String model;

    private Short year;
    private Long price;
    private Integer mileage;

    @Column(name = "engine_type")
    private String engineType;

    private String transmission;

    @Column(name = "body_type")
    private String bodyType;

    private String region;

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBrandSlug() { return brandSlug; }
    public void setBrandSlug(String brandSlug) { this.brandSlug = brandSlug; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public Short getYear() { return year; }
    public void setYear(Short year) { this.year = year; }
    public Long getPrice() { return price; }
    public void setPrice(Long price) { this.price = price; }
    public Integer getMileage() { return mileage; }
    public void setMileage(Integer mileage) { this.mileage = mileage; }
    public String getEngineType() { return engineType; }
    public void setEngineType(String engineType) { this.engineType = engineType; }
    public String getTransmission() { return transmission; }
    public void setTransmission(String transmission) { this.transmission = transmission; }
    public String getBodyType() { return bodyType; }
    public void setBodyType(String bodyType) { this.bodyType = bodyType; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
}
