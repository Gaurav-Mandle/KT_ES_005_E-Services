package com.eservices.model;

public class ServiceItem {
    public enum QualityTier {
        BASIC, STANDARD, PREMIUM
    }

    private int id;
    private int categoryId;
    private String categoryName;
    private String title;
    private String description;
    private String providerName;
    private String providerContact;
    private double cost;
    private QualityTier qualityTier;
    private String location;
    private double avgRating;
    private int ratingCount;

    public ServiceItem() {}

    public ServiceItem(int id, int categoryId, String categoryName, String title,
                       String description, String providerName, String providerContact,
                       double cost, QualityTier qualityTier, String location,
                       double avgRating, int ratingCount) {
        this.id = id;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.title = title;
        this.description = description;
        this.providerName = providerName;
        this.providerContact = providerContact;
        this.cost = cost;
        this.qualityTier = qualityTier;
        this.location = location;
        this.avgRating = avgRating;
        this.ratingCount = ratingCount;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }

    public String getProviderContact() { return providerContact; }
    public void setProviderContact(String providerContact) { this.providerContact = providerContact; }

    public double getCost() { return cost; }
    public void setCost(double cost) { this.cost = cost; }

    public QualityTier getQualityTier() { return qualityTier; }
    public void setQualityTier(QualityTier qualityTier) { this.qualityTier = qualityTier; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public double getAvgRating() { return avgRating; }
    public void setAvgRating(double avgRating) { this.avgRating = avgRating; }

    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
}
