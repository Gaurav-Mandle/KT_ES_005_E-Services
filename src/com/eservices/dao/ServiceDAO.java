package com.eservices.dao;

import com.eservices.model.ServiceItem;
import com.eservices.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class ServiceDAO {

    private static final String BASE_SELECT = """
            SELECT s.id, s.category_id, c.name AS category_name, s.title, s.description,
                   s.provider_name, s.provider_contact, s.cost, s.quality_tier, s.location,
                   COALESCE(AVG(r.score), 0.0) AS avg_rating,
                   COUNT(r.id) AS rating_count
            FROM services s
            JOIN categories c ON s.category_id = c.id
            LEFT JOIN ratings r ON s.id = r.service_id
            """;

    public List<ServiceItem> findAll() throws SQLException {
        String sql = BASE_SELECT + " GROUP BY s.id, s.category_id, c.name, s.title, s.description, " +
                "s.provider_name, s.provider_contact, s.cost, s.quality_tier, s.location " +
                "ORDER BY s.id";
        List<ServiceItem> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public ServiceItem findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE s.id = ? " +
                "GROUP BY s.id, s.category_id, c.name, s.title, s.description, " +
                "s.provider_name, s.provider_contact, s.cost, s.quality_tier, s.location";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public ServiceItem create(ServiceItem item) throws SQLException {
        String sql = "INSERT INTO services (category_id, title, description, provider_name, provider_contact, cost, quality_tier, location) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, item.getCategoryId());
            ps.setString(2, item.getTitle());
            ps.setString(3, item.getDescription());
            ps.setString(4, item.getProviderName());
            ps.setString(5, item.getProviderContact());
            ps.setDouble(6, item.getCost());
            ps.setString(7, item.getQualityTier() != null ? item.getQualityTier().name() : ServiceItem.QualityTier.STANDARD.name());
            ps.setString(8, item.getLocation());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    item.setId(keys.getInt(1));
                }
            }
            return findById(item.getId());
        }
    }

    public ServiceItem update(ServiceItem item) throws SQLException {
        String sql = "UPDATE services SET category_id = ?, title = ?, description = ?, provider_name = ?, " +
                "provider_contact = ?, cost = ?, quality_tier = ?, location = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, item.getCategoryId());
            ps.setString(2, item.getTitle());
            ps.setString(3, item.getDescription());
            ps.setString(4, item.getProviderName());
            ps.setString(5, item.getProviderContact());
            ps.setDouble(6, item.getCost());
            ps.setString(7, item.getQualityTier() != null ? item.getQualityTier().name() : ServiceItem.QualityTier.STANDARD.name());
            ps.setString(8, item.getLocation());
            ps.setInt(9, item.getId());
            int rows = ps.executeUpdate();
            if (rows == 0) {
                return null;
            }
            return findById(item.getId());
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM services WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private ServiceItem mapRow(ResultSet rs) throws SQLException {
        ServiceItem item = new ServiceItem();
        item.setId(rs.getInt("id"));
        item.setCategoryId(rs.getInt("category_id"));
        item.setCategoryName(rs.getString("category_name"));
        item.setTitle(rs.getString("title"));
        item.setDescription(rs.getString("description"));
        item.setProviderName(rs.getString("provider_name"));
        item.setProviderContact(rs.getString("provider_contact"));
        item.setCost(rs.getDouble("cost"));
        item.setQualityTier(ServiceItem.QualityTier.valueOf(rs.getString("quality_tier")));
        item.setLocation(rs.getString("location"));
        item.setAvgRating(Math.round(rs.getDouble("avg_rating") * 100.0) / 100.0);
        item.setRatingCount(rs.getInt("rating_count"));
        return item;
    }
}
