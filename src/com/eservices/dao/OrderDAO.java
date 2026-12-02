package com.eservices.dao;

import com.eservices.model.ServiceOrder;
import com.eservices.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO {

    private static final String BASE_SELECT = """
            SELECT o.id, o.user_id, u.full_name AS user_name, o.service_id,
                   s.title AS service_title, s.provider_name, s.provider_contact,
                   o.order_type, o.notes, o.status, o.created_at
            FROM orders o
            JOIN users u ON o.user_id = u.id
            JOIN services s ON o.service_id = s.id
            """;

    public ServiceOrder create(ServiceOrder order) throws SQLException {
        String sql = "INSERT INTO orders (user_id, service_id, order_type, notes, status) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, order.getUserId());
            ps.setInt(2, order.getServiceId());
            ps.setString(3, order.getOrderType() != null ? order.getOrderType().name() : ServiceOrder.OrderType.ORDER.name());
            ps.setString(4, order.getNotes());
            ps.setString(5, order.getStatus() != null ? order.getStatus().name() : ServiceOrder.Status.PENDING.name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    order.setId(keys.getInt(1));
                }
            }
            return findById(order.getId());
        }
    }

    public ServiceOrder findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE o.id = ?";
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

    public List<ServiceOrder> findByUserId(int userId) throws SQLException {
        String sql = BASE_SELECT + " WHERE o.user_id = ? ORDER BY o.created_at DESC, o.id DESC";
        List<ServiceOrder> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public List<ServiceOrder> findAll() throws SQLException {
        String sql = BASE_SELECT + " ORDER BY o.created_at DESC, o.id DESC";
        List<ServiceOrder> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public boolean updateStatus(int orderId, ServiceOrder.Status status) throws SQLException {
        String sql = "UPDATE orders SET status = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, orderId);
            return ps.executeUpdate() > 0;
        }
    }

    private ServiceOrder mapRow(ResultSet rs) throws SQLException {
        ServiceOrder o = new ServiceOrder();
        o.setId(rs.getInt("id"));
        o.setUserId(rs.getInt("user_id"));
        o.setUserName(rs.getString("user_name"));
        o.setServiceId(rs.getInt("service_id"));
        o.setServiceTitle(rs.getString("service_title"));
        o.setProviderName(rs.getString("provider_name"));
        o.setProviderContact(rs.getString("provider_contact"));
        o.setOrderType(ServiceOrder.OrderType.valueOf(rs.getString("order_type")));
        o.setNotes(rs.getString("notes"));
        o.setStatus(ServiceOrder.Status.valueOf(rs.getString("status")));
        o.setCreatedAt(rs.getTimestamp("created_at"));
        return o;
    }
}
