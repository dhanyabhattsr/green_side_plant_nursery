package com.greenside.dao;

import com.greenside.model.Product;
import com.greenside.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for the MySQL products table.
 */
public class ProductDAO {

    private static final String SQL_FIND_ALL =
            "SELECT id, mongo_id, name, price, image, description, created_at FROM products ORDER BY id ASC";

    private static final String SQL_FIND_BY_ID =
            "SELECT id, mongo_id, name, price, image, description, created_at FROM products WHERE id = ? LIMIT 1";

    private static final String SQL_INSERT =
            "INSERT INTO products (mongo_id, name, price, image, description) VALUES (?, ?, ?, ?, ?)";

    public List<Product> findAll() throws SQLException {
        List<Product> products = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                products.add(mapRow(rs));
            }
        }
        return products;
    }

    public Optional<Product> findById(int id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Product createProduct(Product product) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            if (product.getMongoId() != null) {
                ps.setString(1, product.getMongoId());
            } else {
                ps.setNull(1, Types.VARCHAR);
            }
            ps.setString(2, product.getName());
            ps.setBigDecimal(3, product.getPrice());
            ps.setString(4, product.getImage());
            if (product.getDescription() != null) {
                ps.setString(5, product.getDescription());
            } else {
                ps.setNull(5, Types.VARCHAR);
            }

            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new SQLException("Creating product failed, no rows affected.");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    product.setId(keys.getInt(1));
                }
            }
            return product;
        }
    }

    private Product mapRow(ResultSet rs) throws SQLException {
        return new Product(
                rs.getInt("id"),
                rs.getString("mongo_id"),
                rs.getString("name"),
                rs.getBigDecimal("price"),
                rs.getString("image"),
                rs.getString("description"),
                rs.getTimestamp("created_at")
        );
    }
}
