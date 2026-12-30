package com.greenside.dao;

import com.greenside.model.Contact;
import com.greenside.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for the MySQL contacts table.
 */
public class ContactDAO {

    private static final String SQL_INSERT =
            "INSERT INTO contacts (name, email, message) VALUES (?, ?, ?)";

    private static final String SQL_FIND_ALL =
            "SELECT id, name, email, message, created_at FROM contacts ORDER BY created_at DESC, id DESC";

    public Contact createContact(Contact contact) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, contact.getName());
            ps.setString(2, contact.getEmail());
            ps.setString(3, contact.getMessage());

            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new SQLException("Saving contact message failed, no rows affected.");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    contact.setId(keys.getInt(1));
                }
            }
            return contact;
        }
    }

    public List<Contact> findAll() throws SQLException {
        List<Contact> contacts = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                contacts.add(new Contact(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("message"),
                        rs.getTimestamp("created_at")
                ));
            }
        }
        return contacts;
    }
}
