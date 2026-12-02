package com.eservices.dao;

import com.eservices.model.Feedback;
import com.eservices.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class FeedbackDAO {

    private static final String BASE_SELECT = """
            SELECT f.id, f.user_id, u.full_name AS user_name, f.service_id,
                   s.title AS service_title, f.comment, f.created_at
            FROM feedbacks f
            JOIN users u ON f.user_id = u.id
            JOIN services s ON f.service_id = s.id
            """;

    public Feedback create(Feedback feedback) throws SQLException {
        String sql = "INSERT INTO feedbacks (user_id, service_id, comment) VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, feedback.getUserId());
            ps.setInt(2, feedback.getServiceId());
            ps.setString(3, feedback.getComment());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    feedback.setId(keys.getInt(1));
                }
            }
            return findById(feedback.getId());
        }
    }

    public Feedback findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE f.id = ?";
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

    public List<Feedback> findByServiceId(int serviceId) throws SQLException {
        String sql = BASE_SELECT + " WHERE f.service_id = ? ORDER BY f.created_at DESC, f.id DESC";
        List<Feedback> list = new ArrayList<>();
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

    public List<Feedback> findAll() throws SQLException {
        String sql = BASE_SELECT + " ORDER BY f.created_at DESC, f.id DESC";
        List<Feedback> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    private Feedback mapRow(ResultSet rs) throws SQLException {
        Feedback f = new Feedback();
        f.setId(rs.getInt("id"));
        f.setUserId(rs.getInt("user_id"));
        f.setUserName(rs.getString("user_name"));
        f.setServiceId(rs.getInt("service_id"));
        f.setServiceTitle(rs.getString("service_title"));
        f.setComment(rs.getString("comment"));
        f.setCreatedAt(rs.getTimestamp("created_at"));
        return f;
    }
}
