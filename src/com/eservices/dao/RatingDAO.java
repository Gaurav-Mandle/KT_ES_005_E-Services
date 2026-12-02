package com.eservices.dao;

import com.eservices.model.Rating;
import com.eservices.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class RatingDAO {

    private static final String BASE_SELECT = """
            SELECT r.id, r.user_id, u.full_name AS user_name, r.service_id,
                   s.title AS service_title, s.provider_name, r.score, r.review, r.created_at
            FROM ratings r
            JOIN users u ON r.user_id = u.id
            JOIN services s ON r.service_id = s.id
            """;

    public void upsert(Rating rating) throws SQLException {
        String sql = """
                INSERT INTO ratings (user_id, service_id, score, review)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE score = VALUES(score), review = VALUES(review), created_at = CURRENT_TIMESTAMP
                """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, rating.getUserId());
            ps.setInt(2, rating.getServiceId());
            ps.setInt(3, rating.getScore());
            ps.setString(4, rating.getReview());
            ps.executeUpdate();
        }
    }

    public List<Rating> findByServiceId(int serviceId) throws SQLException {
        String sql = BASE_SELECT + " WHERE r.service_id = ? ORDER BY r.created_at DESC, r.id DESC";
        List<Rating> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, serviceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public List<Rating> findAll() throws SQLException {
        String sql = BASE_SELECT + " ORDER BY r.created_at DESC, r.id DESC";
        List<Rating> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    private Rating mapRow(ResultSet rs) throws SQLException {
        Rating r = new Rating();
        r.setId(rs.getInt("id"));
        r.setUserId(rs.getInt("user_id"));
        r.setUserName(rs.getString("user_name"));
        r.setServiceId(rs.getInt("service_id"));
        r.setServiceTitle(rs.getString("service_title"));
        r.setProviderName(rs.getString("provider_name"));
        r.setScore(rs.getInt("score"));
        r.setReview(rs.getString("review"));
        r.setCreatedAt(rs.getTimestamp("created_at"));
        return r;
    }
}
