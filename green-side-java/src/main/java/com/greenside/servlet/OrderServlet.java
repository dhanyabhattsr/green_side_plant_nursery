package com.greenside.servlet;

import com.greenside.dao.OrderDAO;
import com.greenside.dao.ProductDAO;
import com.greenside.model.Order;
import com.greenside.model.OrderItem;
import com.greenside.model.Product;
import com.greenside.util.JsonUtil;
import com.greenside.util.TokenUtil;
import com.greenside.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Handles protected order endpoints:
 *   POST /api/orders      (places an order using server-verified product prices)
 *   GET  /api/orders/my   (returns full order history for the logged-in user)
 */
public class OrderServlet extends HttpServlet {

    private transient OrderDAO orderDAO;
    private transient ProductDAO productDAO;

    @Override
    public void init() throws ServletException {
        this.orderDAO = new OrderDAO();
        this.productDAO = new ProductDAO();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        if (pathInfo != null && !"/".equals(pathInfo)) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found");
            return;
        }

        Integer userId = authenticate(req, resp);
        if (userId == null) {
            return;
        }

        try {
            OrderRequest body = JsonUtil.readJson(req, OrderRequest.class);

            if (body.items == null || body.items.isEmpty()) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Cart is empty");
                return;
            }
            if (!ValidationUtil.isValidPaymentMethod(body.paymentMethod)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please select a valid payment method");
                return;
            }

            String paymentMethod = body.paymentMethod.trim();
            if (("UPI".equals(paymentMethod) || "Credit Card".equals(paymentMethod))
                    && ValidationUtil.isBlank(body.paymentInfo)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Payment details are required for " + paymentMethod);
                return;
            }

            String sanitizedPaymentInfo = ValidationUtil.sanitizePaymentInfo(paymentMethod, body.paymentInfo);

            List<OrderItem> orderItems = new ArrayList<>();
            BigDecimal computedTotal = BigDecimal.ZERO;

            for (OrderItemRequest itemReq : body.items) {
                if (itemReq == null || itemReq.quantity <= 0 || itemReq.quantity > 1000) {
                    JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                            "Each item must have a valid quantity between 1 and 1000");
                    return;
                }

                Integer productId = itemReq.productId != null ? itemReq.productId : itemReq.id;
                if (productId == null || productId <= 0) {
                    JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                            "Each cart item must reference a valid product ID");
                    return;
                }

                // Always look up authoritative price and name from MySQL to prevent tampering
                Optional<Product> productOpt = productDAO.findById(productId);
                if (productOpt.isEmpty()) {
                    JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                            "Product not found with ID: " + productId);
                    return;
                }

                Product product = productOpt.get();
                OrderItem orderItem = new OrderItem(
                        product.getId(),
                        product.getName(),
                        product.getPrice(),
                        itemReq.quantity
                );
                orderItems.add(orderItem);

                BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(itemReq.quantity));
                computedTotal = computedTotal.add(lineTotal);
            }

            Order order = new Order();
            order.setUserId(userId);
            order.setItems(orderItems);
            order.setTotalAmount(computedTotal);
            order.setPaymentMethod(paymentMethod);
            order.setPaymentInfo(sanitizedPaymentInfo);
            order.setStatus("PLACED");

            Order savedOrder = orderDAO.createOrder(order);

            Map<String, Object> responseBody = new LinkedHashMap<>();
            responseBody.put("message", "Order placed successfully");
            responseBody.put("order", savedOrder);

            JsonUtil.sendJson(resp, HttpServletResponse.SC_CREATED, responseBody);

        } catch (IllegalArgumentException e) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            getServletContext().log("Database error placing order", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to place order right now");
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        if (!"/my".equals(pathInfo)) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found");
            return;
        }

        Integer userId = authenticate(req, resp);
        if (userId == null) {
            return;
        }

        try {
            List<Order> orders = orderDAO.findByUserId(userId);
            JsonUtil.sendJson(resp, HttpServletResponse.SC_OK, orders);
        } catch (SQLException e) {
            getServletContext().log("Database error fetching order history", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to fetch orders right now");
        }
    }

    private Integer authenticate(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String token = JsonUtil.extractBearerToken(req);
        if (token == null) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "No token, not authorized");
            return null;
        }

        try {
            Integer userId = TokenUtil.verifyAndGetUserId(token);
            if (userId == null) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Token failed or expired");
                return null;
            }
            return userId;
        } catch (IllegalStateException e) {
            getServletContext().log("Token configuration error", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server authentication misconfigured");
            return null;
        }
    }

    private static class OrderRequest {
        List<OrderItemRequest> items;
        String paymentMethod;
        String paymentInfo;
    }

    private static class OrderItemRequest {
        Integer id;
        Integer productId;
        int quantity;
    }
}
