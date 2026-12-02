package com.eservices.model;

import java.sql.Timestamp;

public class ServiceOrder {
    public enum OrderType {
        ORDER, CONTACT_REQUEST
    }

    public enum Status {
        PENDING, CONFIRMED, COMPLETED, CANCELLED
    }

    private int id;
    private int userId;
    private String userName;
    private int serviceId;
    private String serviceTitle;
    private String providerName;
    private String providerContact;
    private OrderType orderType;
    private String notes;
    private Status status;
    private Timestamp createdAt;

    public ServiceOrder() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public int getServiceId() { return serviceId; }
    public void setServiceId(int serviceId) { this.serviceId = serviceId; }

    public String getServiceTitle() { return serviceTitle; }
    public void setServiceTitle(String serviceTitle) { this.serviceTitle = serviceTitle; }

    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }

    public String getProviderContact() { return providerContact; }
    public void setProviderContact(String providerContact) { this.providerContact = providerContact; }

    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
