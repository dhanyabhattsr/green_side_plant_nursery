package com.greenside.servlet;

import com.greenside.dao.ProductDAO;
import com.greenside.model.Product;
import com.greenside.util.JsonUtil;
import com.greenside.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Handles product catalog endpoints:
 *   GET  /api/products
 *   GET  /api/products/{id}
 *   POST /api/products
 */
public class ProductServlet extends HttpServlet {

    private transient ProductDAO productDAO;

    @Override
    public void init() throws ServletException {
        this.productDAO = new ProductDAO();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();

        try {
            if (pathInfo == null || "/".equals(pathInfo)) {
                List<Product> products = productDAO.findAll();
                JsonUtil.sendJson(resp, HttpServletResponse.SC_OK, products);
                return;
            }

            String idPart = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
            int productId;
            try {
                productId = Integer.parseInt(idPart);
            } catch (NumberFormatException e) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid product ID");
                return;
            }

            Optional<Product> product = productDAO.findById(productId);
            if (product.isEmpty()) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Product not found");
                return;
            }

            JsonUtil.sendJson(resp, HttpServletResponse.SC_OK, product.get());

        } catch (SQLException e) {
            getServletContext().log("Database error fetching products", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load products right now");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            ProductRequest body = JsonUtil.readJson(req, ProductRequest.class);

            String name = ValidationUtil.trimToNull(body.name);
            String image = ValidationUtil.trimToNull(body.image);
            String description = body.description == null ? "" : body.description.trim();
            BigDecimal price = body.price;

            if (name == null || image == null || price == null) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Product name, price, and image are required");
                return;
            }
            if (ValidationUtil.exceedsLength(name, 150) || ValidationUtil.exceedsLength(image, 255)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Product name or image path exceeds maximum length");
                return;
            }
            if (price.compareTo(BigDecimal.ZERO) < 0) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Price must be zero or greater");
                return;
            }

            Product newProduct = new Product(name, price, image, description);
            Product created = productDAO.createProduct(newProduct);

            JsonUtil.sendJson(resp, HttpServletResponse.SC_CREATED, created);

        } catch (IllegalArgumentException e) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            getServletContext().log("Database error creating product", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to save product right now");
        }
    }

    private static class ProductRequest {
        String name;
        BigDecimal price;
        String image;
        String description;
    }
}
