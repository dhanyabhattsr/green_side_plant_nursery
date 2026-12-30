package com.greenside.servlet;

import com.greenside.dao.ContactDAO;
import com.greenside.model.Contact;
import com.greenside.util.JsonUtil;
import com.greenside.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Handles contact form submissions:
 *   POST /api/contact
 */
public class ContactServlet extends HttpServlet {

    private transient ContactDAO contactDAO;

    @Override
    public void init() throws ServletException {
        this.contactDAO = new ContactDAO();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            ContactRequest body = JsonUtil.readJson(req, ContactRequest.class);

            String name = ValidationUtil.trimToNull(body.name);
            String email = ValidationUtil.normalizeEmail(body.email);
            String message = ValidationUtil.trimToNull(body.message);

            if (name == null || email == null || message == null) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "All fields required");
                return;
            }
            if (ValidationUtil.exceedsLength(name, 100)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Name must be 100 characters or fewer");
                return;
            }
            if (!ValidationUtil.isValidEmail(email) || ValidationUtil.exceedsLength(email, 150)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please enter a valid email address");
                return;
            }
            if (ValidationUtil.exceedsLength(message, 2000)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Message must be 2000 characters or fewer");
                return;
            }

            Contact contact = new Contact(name, email, message);
            contactDAO.createContact(contact);

            JsonUtil.sendMessage(resp, HttpServletResponse.SC_OK, "Saved successfully");

        } catch (IllegalArgumentException e) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            getServletContext().log("Database error saving contact message", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to send message right now");
        }
    }

    private static class ContactRequest {
        String name;
        String email;
        String message;
    }
}
