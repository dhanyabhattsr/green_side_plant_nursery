# Green Side Plant Nursery

A full-stack e-commerce web application built with **Core Java**, **Jakarta Servlets**, **JDBC**, **MySQL**, **Apache Maven**, and **Apache Tomcat**—paired with a responsive HTML5, CSS3, and JavaScript frontend.

## Features

- **Dynamic Plant Catalog:** Browse plant products loaded directly from MySQL via REST API.
- **User Authentication:** Register and log in with **BCrypt** salted password hashing and stateless **HMAC-SHA256 (HS256) JWT** authentication (pure Java, no Spring Security).
- **Shopping Cart:** Add/remove plants, adjust quantities, and persist cart state in `localStorage`.
- **Secure Checkout:** Atomic **JDBC transactions** across `orders` and `order_items`, server-side price recalculation from MySQL to prevent tampering, and masked credit card storage.
- **Order History:** View all past orders (newest first) with line items loaded via a single `LEFT JOIN` query.
- **Contact Form:** Server-validated customer inquiry submissions stored in MySQL.
- **Responsive UI:** Light/dark theme toggle, smooth scroll animations, and mobile navigation menu.

## Tech Stack

| Layer | Technology |
| --- | --- |
| **Frontend** | HTML5, CSS3, Vanilla JavaScript |
| **Backend** | Core Java (Java 17+ target / JDK 22) |
| **Web Layer** | Jakarta Servlet API 6.0 |
| **Database Access** | JDBC (`PreparedStatement`, manual transactions) |
| **Database** | MySQL 8.0 (InnoDB, `utf8mb4`) |
| **JSON & Security** | Google Gson, jBCrypt, `javax.crypto.Mac` (HS256 JWT) |
| **Build & Server** | Apache Maven (WAR packaging), Apache Tomcat 10.1.x |

## Project Structure

```text
green-side-java/
├── pom.xml
├── .gitignore
├── database/
│   └── schema.sql                   # MySQL 8.0 database & tables DDL
└── src/main/
    ├── java/com/greenside/
    │   ├── dao/                     # JDBC Data Access Objects (PreparedStatement)
    │   │   ├── ContactDAO.java
    │   │   ├── OrderDAO.java
    │   │   ├── ProductDAO.java
    │   │   └── UserDAO.java
    │   ├── filter/
    │   │   └── CorsFilter.java      # CORS headers & OPTIONS preflight handling
    │   ├── model/                   # POJO / JavaBean models
    │   │   ├── Contact.java
    │   │   ├── Order.java
    │   │   ├── OrderItem.java
    │   │   ├── Product.java
    │   │   └── User.java
    │   ├── servlet/                 # HTTP Servlet controllers
    │   │   ├── AuthServlet.java
    │   │   ├── ContactServlet.java
    │   │   ├── OrderServlet.java
    │   │   └── ProductServlet.java
    │   └── util/                    # Shared infrastructure & security helpers
    │       ├── DBConnection.java
    │       ├── JsonUtil.java
    │       ├── PasswordUtil.java
    │       ├── TokenUtil.java
    │       └── ValidationUtil.java
    ├── resources/
    │   └── db.properties.example    # Config template (copy to db.properties)
    └── webapp/
        ├── WEB-INF/web.xml          # Servlet & filter mappings (Jakarta 6.0)
        ├── index.html               # Storefront UI
        └── assets/                  # CSS, JS, and images
```

## REST API Endpoints

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/signup` | Public | Register a new customer account |
| `POST` | `/api/auth/login` | Public | Authenticate and receive an HS256 Bearer token |
| `GET` | `/api/products` | Public | List all plant products |
| `GET` | `/api/products/{id}` | Public | Fetch a single product by ID |
| `POST` | `/api/products` | Public | Add a new product |
| `POST` | `/api/orders` | Bearer Token | Place an order (server-verified pricing) |
| `GET` | `/api/orders/my` | Bearer Token | Fetch the logged-in user's order history |
| `POST` | `/api/contact` | Public | Submit a contact form inquiry |

## Setup & Running Locally

### Prerequisites
- JDK 17 or newer (tested with JDK 22)
- Apache Maven 3.9+
- MySQL Server 8.0 (and MySQL Workbench)
- Apache Tomcat 10.1.x

### 1. Create the MySQL Database
Open `database/schema.sql` in **MySQL Workbench** and execute it to create the `plant_nursery` database and its 5 tables (`users`, `products`, `orders`, `order_items`, `contacts`).

### 2. Configure Credentials
Copy the example properties file and update your local values:
```powershell
copy src\main\resources\db.properties.example src\main\resources\db.properties
```
Set your `db.username`, `db.password`, and a strong random `app.token.secret` (32+ characters). You can also override these via environment variables (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `APP_TOKEN_SECRET`).

### 3. Build the WAR File
```powershell
mvn clean package
```
This generates `target/green-side-nursery.war`.

### 4. Deploy to Apache Tomcat 10.1
1. Ensure `JAVA_HOME` is set to your JDK directory (for example, `C:\Program Files\Java\jdk-22`).
2. Copy `target/green-side-nursery.war` into `<TOMCAT_HOME>\webapps\`.
3. Start Tomcat: `<TOMCAT_HOME>\bin\startup.bat` (or `startup.sh` on macOS/Linux).
4. Open in your browser:
   ```text
   http://localhost:8080/green-side-nursery/
   ```

## Security Highlights
- Parameterized `PreparedStatement` queries across all DAOs to prevent SQL injection.
- BCrypt password hashing with random per-user salts; `User.passwordHash` marked `transient` so it is never serialized.
- Constant-time HMAC-SHA256 signature verification (`MessageDigest.isEqual`) with token expiration.
- Credit card numbers are masked to `XXXX-XXXX-1234` before storage; CVVs are never persisted.
- Server-side price recalculation using `BigDecimal` prevents client-side cart tampering.
- Real credentials (`db.properties`) and build artifacts (`target/`) are excluded via `.gitignore`.
