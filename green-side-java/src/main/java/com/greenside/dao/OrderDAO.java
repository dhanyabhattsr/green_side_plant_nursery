package com.greenside.dao;

import com.greenside.model.Order;
import com.greenside.model.OrderItem;
import com.greenside.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data Access Object for orders and order_items tables.
 * Inserts orders atomically inside a JDBC transaction and fetches full
 * order history for a user in a single JOIN query.
 */
public class OrderDAO {

    private static final String SQL_INSERT_ORDER =
            "INSERT INTO orders (user_id, total_amount, payment_method, payment_info, status) " +
            "VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_INSERT_ITEM =
            "INSERT INTO order_items (order_id, product_id, product_name, unit_price, quantity) " +
            "VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_FIND_BY_USER =
            "SELECT o.id AS order_id, o.user_id, o.total_amount, o.payment_method, o.payment_info, " +
            "       o.status, o.created_at, o.updated_at, " +
            "       oi.id AS item_id, oi.product_id, oi.product_name, oi.unit_price, oi.quantity " +
            "FROM orders o " +
            "LEFT JOIN order_items oi ON oi.order_id = o.id " +
            "WHERE o.user_id = ? " +
            "ORDER BY o.created_at DESC, o.id DESC, oi.id ASC";

    /**
     * Creates an order and all its items inside one database transaction.
     */
    public Order createOrder(Order order) throws SQLException {
        Connection conn = null;
        boolean originalAutoCommit = true;

        try {
            conn = DBConnection.getConnection();
            originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            String status = (order.getStatus() == null || order.getStatus().isBlank())
                    ? "PLACED"
                    : order.getStatus();
            order.setStatus(status);

            try (PreparedStatement orderPs = conn.prepareStatement(SQL_INSERT_ORDER, Statement.RETURN_GENERATED_KEYS)) {
                orderPs.setInt(1, order.getUserId());
                orderPs.setBigDecimal(2, order.getTotalAmount());
                orderPs.setString(3, order.getPaymentMethod());
                if (order.getPaymentInfo() != null && !order.getPaymentInfo().isBlank()) {
                    orderPs.setString(4, order.getPaymentInfo());
                } else {
                    orderPs.setNull(4, Types.VARCHAR);
                }
                orderPs.setString(5, status);

                int rows = orderPs.executeUpdate();
                if (rows == 0) {
                    throw new SQLException("Creating order failed, no rows affected.");
                }

                try (ResultSet keys = orderPs.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Creating order failed, no generated ID obtained.");
                    }
                    order.setId(keys.getInt(1));
                }
            }

            try (PreparedStatement itemPs = conn.prepareStatement(SQL_INSERT_ITEM, Statement.RETURN_GENERATED_KEYS)) {
                for (OrderItem item : order.getItems()) {
                    item.setOrderId(order.getId());
                    itemPs.setInt(1, order.getId());
                    if (item.getProductId() != null && item.getProductId() > 0) {
                        itemPs.setInt(2, item.getProductId());
                    } else {
                        itemPs.setNull(2, Types.INTEGER);
                    }
                    itemPs.setString(3, item.getProductName());
                    itemPs.setBigDecimal(4, item.getUnitPrice());
                    itemPs.setInt(5, item.getQuantity());
                    itemPs.addBatch();
                }
                itemPs.executeBatch();
            }

            conn.commit();
            return order;

        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
            }
            throw e;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Best effort cleanup before close
                }
                try {
                    conn.close();
                } catch (SQLException ignored) {
                    // Best effort close
                }
            }
        }
    }

    /**
     * Retrieves all orders for a user (newest first) along with their line items.
     */
    public List<Order> findByUserId(int userId) throws SQLException {
        Map<Integer, Order> orderMap = new LinkedHashMap<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_USER)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int orderId = rs.getInt("order_id");
                    Order order = orderMap.get(orderId);

                    if (order == null) {
                        order = new Order(
                                orderId,
                                rs.getInt("user_id"),
                                new ArrayList<>(),
                                rs.getBigDecimal("total_amount"),
                                rs.getString("payment_method"),
                                rs.getString("payment_info"),
                                rs.getString("status"),
                                rs.getTimestamp("created_at"),
                                rs.getTimestamp("updated_at")
                        );
                        orderMap.put(orderId, order);
                    }

                    int itemId = rs.getInt("item_id");
                    if (!rs.wasNull()) {
                        int rawProductId = rs.getInt("product_id");
                        Integer productId = rs.wasNull() ? null : rawProductId;

                        OrderItem item = new OrderItem(
                                itemId,
                                orderId,
                                productId,
                                rs.getString("product_name"),
                                rs.getBigDecimal("unit_price"),
                                rs.getInt("quantity")
                        );
                        order.getItems().add(item);
                    }
                }
            }
        }

        return new ArrayList<>(orderMap.values());
    }
}
