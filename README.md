# Sales Savvy — Backend

The backend REST API for **Sales Savvy**, an e-commerce application. Built with **Java 17**, **Spring Boot 3**, **Spring Data JPA**, and **MySQL**, it provides services for authentication, product and category management, shopping carts, orders, and Razorpay payment processing.

**Frontend repository:** https://github.com/Mahadevswamy06/SalesSavvy-Frontend  
**Live frontend:** https://salessavvy-frontend-nine.vercel.app/

## Overview

The backend follows a layered structure with REST controllers, service classes, JPA entities, and repositories. It connects the React frontend to the MySQL database and integrates Razorpay for payment order creation and verification.

## Features

- REST APIs for products and categories
- User login and logout
- JWT-based authentication using an HTTP-only authentication cookie
- Hashed session-token storage in the database
- Trusted-origin and custom-header CSRF checks for state-changing requests
- Server-side cart total calculation and Razorpay payment amount/status verification
- Password-change session revocation
- Customer and administrator functionality
- Cart and order management
- Razorpay order creation and payment verification
- MySQL persistence using Spring Data JPA and Hibernate
- Configurable CORS and cookie settings for frontend integration
- Product image handling

## Technology Stack

- **Java 17**
- **Spring Boot 3.4.1**
- **Spring Web** — REST API endpoints
- **Spring Data JPA / Hibernate** — persistence and ORM
- **MySQL** — relational database
- **JJWT 0.11.5** — JWT support
- **Razorpay Java SDK 1.4.8** — payment integration
- **Maven** — dependency and build management

## Project Structure

```text
SalesSavvy-Backend/
├── src/
│   ├── main/
│   │   ├── java/com/example/demo/
│   │   │   ├── admincontrollers/  # Administrator endpoints
│   │   │   ├── adminservices/     # Administrator business logic
│   │   │   ├── config/            # Application configuration
│   │   │   ├── controller/        # REST API controllers
│   │   │   ├── dto/               # Request and response objects
│   │   │   ├── entity/            # JPA entities
│   │   │   ├── filter/            # Authentication filter
│   │   │   ├── repository/        # Spring Data repositories
│   │   │   └── service/           # Application business logic
│   │   └── resources/
│   │       └── application.properties
│   └── test/
├── database/                      # Database scripts, when present
├── pom.xml
├── mvnw
└── Dockerfile
```

## Getting Started

### Prerequisites

- Java 17 or later
- MySQL Server
- Maven (or use the included Maven Wrapper)
- Razorpay account and API credentials for payment testing

### 1. Clone the repository

```bash
git clone https://github.com/Mahadevswamy06/SalesSavvy-Backend.git
cd SalesSavvy-Backend
```

### 2. Create the database

Create a MySQL database:

```sql
CREATE DATABASE salessavvy;
```

Ensure the database user has the required permissions. Review the project's database scripts and schema before applying changes to an existing database.

### 3. Configure environment variables

The application reads its configuration from environment variables referenced in `src/main/resources/application.properties`.

Configure the following variables in your IDE run configuration, terminal environment, or deployment platform:

| Variable | Purpose |
|---|---|
| `PORT` or `SERVER_PORT` | Application port; defaults to `9090` |
| `DB_URL` | MySQL JDBC connection URL |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |
| `DDL_AUTO` | Hibernate schema-management setting |
| `JWT_SECRET` | Secret used to sign JWTs |
| `JWT_EXPIRATION` | JWT expiration configuration |
| `RAZORPAY_KEY_ID` | Razorpay public Key ID |
| `RAZORPAY_KEY_SECRET` | Razorpay private Key Secret |
| `FRONTEND_ORIGIN` | Allowed frontend origin, e.g. `http://localhost:5174` |
| `COOKIE_SECURE` | Whether the authentication cookie requires HTTPS; set `true` in production |
| `COOKIE_SAME_SITE` | SameSite policy; use `None` with `COOKIE_SECURE=true` when frontend and API are on different sites |

Example local configuration values (replace credentials and secrets with your own):

```env
SERVER_PORT=9090
DB_URL=jdbc:mysql://localhost:3306/salessavvy
DB_USERNAME=your_mysql_username
DB_PASSWORD=your_mysql_password
DDL_AUTO=update
JWT_SECRET=replace_with_a_long_random_secret
JWT_EXPIRATION=3600000
RAZORPAY_KEY_ID=your_razorpay_key_id
RAZORPAY_KEY_SECRET=your_razorpay_key_secret
FRONTEND_ORIGIN=http://localhost:5174
COOKIE_SECURE=false
COOKIE_SAME_SITE=Lax
```

> Spring Boot does not automatically load a plain `.env` file. Set these variables in your operating system, IDE, or hosting provider. Do not commit real credentials.

### 4. Run the application

**Windows:**

```bash
mvnw.cmd spring-boot:run
```

**macOS / Linux:**

```bash
./mvnw spring-boot:run
```

The API runs at:

```text
http://localhost:9090
```

The API base path is:

```text
http://localhost:9090/api
```

## Main API Areas

The controllers are organized around these API areas:

| Area | Base path / controller mapping |
|---|---|
| Authentication | `/api/auth` |
| Products | `/api/products` |
| Categories | `/api/categories` |
| Cart | `/api/cart` |
| Orders | `/api/orders` |
| Payments | `/api/payment` |
| User account | `/api/users` |
| Wishlist | `/api/wishlist` |
| Administrator products | `/admin/products` |

Refer to the controller classes for the supported HTTP methods, request payloads, and authorization requirements.

## Frontend Integration

Use the [Sales Savvy Frontend](https://github.com/Mahadevswamy06/SalesSavvy-Frontend) repository for the React application.

For local development:

- Frontend: `http://localhost:5174`
- Backend: `http://localhost:9090`
- Frontend API base URL: `http://localhost:9090/api`

The backend CORS and cookie configuration must match the frontend origin exactly. For separate production sites such as Vercel and Render, set `COOKIE_SECURE=true` and `COOKIE_SAME_SITE=None`; HTTPS is required. The backend also requires the exact configured origin and the `X-Requested-With: XMLHttpRequest` header for state-changing authenticated requests.

## Deployment

The backend can be deployed to a Java-compatible hosting platform with access to a MySQL database.

Before deploying:

1. Configure all required environment variables in the hosting platform.
2. Use a dedicated database user rather than the MySQL root account.
3. Use a strong, unique JWT secret.
4. Set `FRONTEND_ORIGIN` to the exact deployed frontend origin.
5. Enable secure cookies when serving over HTTPS.
6. Use a production-appropriate schema strategy, such as reviewed database migrations and Hibernate validation.
7. Configure Razorpay credentials in the backend environment only.

## Security Notes

- Never commit database credentials, JWT secrets, or Razorpay private credentials.
- Keep the Razorpay Key Secret on the backend; only the public Key ID belongs in the frontend configuration.
- Use HTTPS in production.
- Review authentication and role authorization on every protected endpoint.
- Back up production data before applying database changes.
- If credentials have ever been committed to Git history, rotate them; deleting them from the latest commit is not sufficient.

## Related Repository

- **Frontend:** https://github.com/Mahadevswamy06/SalesSavvy-Frontend

---

Developed as a full-stack e-commerce project.
