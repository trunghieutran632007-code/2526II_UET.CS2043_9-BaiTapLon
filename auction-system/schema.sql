-- auction-system/schema.sql
CREATE DATABASE IF NOT EXISTS my_app;
USE my_app;

CREATE TABLE IF NOT EXISTS users (
                                     id           VARCHAR(36)  PRIMARY KEY,
    username     VARCHAR(100) NOT NULL UNIQUE,
    email        VARCHAR(255) NOT NULL UNIQUE,
    passwordHash VARCHAR(255) NOT NULL,
    role         ENUM('BIDDER', 'SELLER', 'ADMIN') NOT NULL DEFAULT 'BIDDER',
    createdAt    DATETIME DEFAULT CURRENT_TIMESTAMP
    );

-- Tạo sẵn 1 tài khoản admin để test
INSERT INTO users (id, username, email, passwordHash, role)
VALUES (UUID(), 'admin', 'admin@auction.com', '1234', 'ADMIN');