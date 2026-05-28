-- auction-system/schema.sql
CREATE DATABASE IF NOT EXISTS my_app;
USE my_app;

-- 1. Bảng người dùng (Admin, Seller, Bidder)
CREATE TABLE IF NOT EXISTS users (
    uid          VARCHAR(36)  PRIMARY KEY,
    username     VARCHAR(100) NOT NULL UNIQUE,
    email        VARCHAR(255) NOT NULL UNIQUE,
    password     VARCHAR(255) NOT NULL,
    role         ENUM('BIDDER', 'SELLER', 'ADMIN') NOT NULL DEFAULT 'BIDDER',
    adminLevel   VARCHAR(50)  DEFAULT NULL,
    rating       DOUBLE       DEFAULT 0.0,
    suspended    BOOLEAN      NOT NULL DEFAULT FALSE,
    createdAt    DATETIME     DEFAULT CURRENT_TIMESTAMP
);

-- Migration cho DB đã tạo trước khi có cột suspended:
--   ALTER TABLE users ADD COLUMN suspended BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Bảng vật phẩm (Art, Electronics, Vehicle dùng chung 1 bảng)
CREATE TABLE IF NOT EXISTS items (
    id           VARCHAR(36)  PRIMARY KEY,
    sellerId     VARCHAR(36)  NOT NULL,
    name         VARCHAR(255) NOT NULL,
    description  TEXT,
    imageUrl     VARCHAR(500),
    `condition`  VARCHAR(100),
    category     ENUM('ART', 'ELECTRONICS', 'VEHICLE') NOT NULL,

    -- Art
    artist       VARCHAR(255) DEFAULT NULL,
    artYear      INT          DEFAULT NULL,
    medium       VARCHAR(255) DEFAULT NULL,

    -- Electronics
    brand        VARCHAR(255) DEFAULT NULL,
    model        VARCHAR(255) DEFAULT NULL,
    warrantyMonths INT        DEFAULT NULL,

    -- Vehicle
    make         VARCHAR(255) DEFAULT NULL,
    vehicleModel VARCHAR(255) DEFAULT NULL,
    vehicleYear  INT          DEFAULT NULL,
    mileage      INT          DEFAULT NULL,

    createdAt    DATETIME     DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (sellerId) REFERENCES users(uid)
);

-- 3. Bảng phiên đấu giá
CREATE TABLE IF NOT EXISTS auctions (
    auctionId    VARCHAR(36)  PRIMARY KEY,
    itemId       VARCHAR(36)  NOT NULL,
    sellerId     VARCHAR(36)  NOT NULL,
    startPrice   DOUBLE       NOT NULL,
    currentPrice DOUBLE       NOT NULL,
    reservePrice DOUBLE       NOT NULL,
    status       ENUM('OPEN', 'RUNNING', 'FINISHED', 'PAID', 'CANCELED') NOT NULL DEFAULT 'OPEN',
    currentLeaderId VARCHAR(36) DEFAULT NULL,
    startTime    DATETIME     NOT NULL,
    endTime      DATETIME     NOT NULL,

    FOREIGN KEY (itemId)          REFERENCES items(id),
    FOREIGN KEY (sellerId)        REFERENCES users(uid),
    FOREIGN KEY (currentLeaderId) REFERENCES users(uid)
);

-- 4. Bảng lịch sử đặt giá
CREATE TABLE IF NOT EXISTS bid_transactions (
    transactionId VARCHAR(36) PRIMARY KEY,
    auctionId     VARCHAR(36) NOT NULL,
    bidderId      VARCHAR(36) NOT NULL,
    amount        DOUBLE      NOT NULL,
    isAutoBid     BOOLEAN     DEFAULT FALSE,
    status        VARCHAR(50) DEFAULT 'VALID',
    timestamp     DATETIME    DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (auctionId) REFERENCES auctions(auctionId),
    FOREIGN KEY (bidderId)  REFERENCES users(uid)
);

-- 5. Bảng cấu hình đặt giá tự động
CREATE TABLE IF NOT EXISTS auto_bid_configs (
    id           VARCHAR(36) PRIMARY KEY,
    auctionId    VARCHAR(36) NOT NULL,
    bidderId     VARCHAR(36) NOT NULL,
    maxBid       DOUBLE      NOT NULL,
    increment    DOUBLE      NOT NULL,
    registeredAt DATETIME    DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (auctionId) REFERENCES auctions(auctionId),
    FOREIGN KEY (bidderId)  REFERENCES users(uid)
);

-- Tạo sẵn 1 tài khoản admin để test
INSERT INTO users (uid, username, email, password, role, adminLevel)
VALUES (UUID(), 'admin', 'admin@auction.com', '1234', 'ADMIN', 'STANDARD');
