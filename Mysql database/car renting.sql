-- IUDrive: database "car_renting" (khớp với code backend trên nhánh feature/connect-be + bổ sung schema từ car_renting_backup.sql)
-- Chạy trên database TRỐNG. Nếu đã có car_renting cũ thì xóa hoặc đổi tên nó trước.
-- Tài khoản demo: admin@iudrive.vn / admin123, user@demo.com / user123, owner@demo.com / owner123
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS car_renting CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE car_renting;

CREATE TABLE `users` (
  `role` varchar(31) NOT NULL,
  `user_id` int NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(100) NOT NULL,
  `email_verified` bit(1) NOT NULL,
  `full_name` varchar(100) NOT NULL,
  `is_active` bit(1) NOT NULL,
  `last_login` datetime(6) DEFAULT NULL,
  `password_hash` varchar(255) NOT NULL,
  `phone_number` varchar(20) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  UNIQUE KEY `UK9q63snka3mdh91as4io72espi` (`phone_number`),
  CONSTRAINT `users_chk_1` CHECK ((`role` in (_utf8mb4'ADMIN',_utf8mb4'OWNER',_utf8mb4'RENTER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `cars` (
  `car_id` int NOT NULL AUTO_INCREMENT,
  `owner_id` int DEFAULT NULL,
  `brand` varchar(60) NOT NULL,
  `city` varchar(80) NOT NULL,
  `color` varchar(30) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `deposit` decimal(12,2) DEFAULT NULL,
  `driver_fee` decimal(12,2) DEFAULT NULL,
  `driver_only` bit(1) NOT NULL,
  `fuel` varchar(30) NOT NULL,
  `image` varchar(255) DEFAULT NULL,
  `is_new` bit(1) NOT NULL,
  `km_limit` int DEFAULT NULL,
  `model` varchar(80) NOT NULL,
  `plate` varchar(30) NOT NULL,
  `price_per_day` decimal(12,2) NOT NULL,
  `price_per_km` decimal(10,2) DEFAULT NULL,
  `seats` int NOT NULL,
  `status` varchar(30) NOT NULL,
  `transmission` varchar(30) NOT NULL,
  `type` varchar(30) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `year` int NOT NULL,
  PRIMARY KEY (`car_id`),
  UNIQUE KEY `UKh47vv10sihuuf1d7ea6ehgvh9` (`plate`),
  KEY `fk_cars_owner` (`owner_id`),
  CONSTRAINT `fk_cars_owner` FOREIGN KEY (`owner_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `discounts` (
  `discount_id` int NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `code` varchar(40) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `expires_at` date DEFAULT NULL,
  `max_discount` decimal(12,2) DEFAULT NULL,
  `min_total` decimal(12,2) DEFAULT NULL,
  `type` varchar(20) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `usage_limit` int DEFAULT NULL,
  `used_count` int NOT NULL,
  `valid_from` datetime DEFAULT NULL,
  `valid_to` datetime DEFAULT NULL,
  `discount_value` decimal(12,2) NOT NULL,
  PRIMARY KEY (`discount_id`),
  UNIQUE KEY `UKbc29q3wh0lqhy0k84bx3afk08` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `driver_licenses` (
  `license_id` int NOT NULL AUTO_INCREMENT,
  `expiry_date` date NOT NULL,
  `issue_date` date NOT NULL,
  `license_class` varchar(10) NOT NULL,
  `license_number` varchar(50) NOT NULL,
  `verification_status` varchar(255) NOT NULL,
  `user_id` int NOT NULL,
  `verified_by` int DEFAULT NULL,
  `created_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`license_id`),
  UNIQUE KEY `UKi5gpcawunmdmhmffk0xye5xcy` (`license_number`),
  UNIQUE KEY `UKrgct3hx1w5raqpwkp8l99p4w1` (`user_id`),
  KEY `FKgfglrx4oa2ehxx49k7fb919am` (`verified_by`),
  CONSTRAINT `FK5eig49t4k25wdo7b0hs547kue` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKgfglrx4oa2ehxx49k7fb919am` FOREIGN KEY (`verified_by`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `drivers` (
  `driver_id` int NOT NULL AUTO_INCREMENT,
  `full_name` varchar(100) NOT NULL,
  `phone_number` varchar(20) NOT NULL,
  `license_number` varchar(50) NOT NULL,
  `license_class` varchar(10) NOT NULL,
  `license_expiry_date` date NOT NULL,
  `fee_per_day` decimal(12,2) NOT NULL,
  `is_active` bit(1) NOT NULL DEFAULT b'1',
  `created_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`driver_id`),
  UNIQUE KEY `uk_drivers_phone` (`phone_number`),
  UNIQUE KEY `uk_drivers_license` (`license_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `bookings` (
  `booking_id` int NOT NULL AUTO_INCREMENT,
  `booking_code` varchar(30) NOT NULL,
  `contact_email` varchar(120) DEFAULT NULL,
  `contact_license` varchar(40) DEFAULT NULL,
  `contact_name` varchar(120) DEFAULT NULL,
  `contact_phone` varchar(30) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `discount_amount` decimal(12,2) NOT NULL,
  `end_date` date NOT NULL,
  `end_datetime` datetime DEFAULT NULL,
  `extras` varchar(255) DEFAULT NULL,
  `final_price` decimal(12,2) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `payment_method` varchar(30) NOT NULL,
  `payment_status` varchar(30) NOT NULL,
  `pickup_location` varchar(150) DEFAULT NULL,
  `start_date` date NOT NULL,
  `start_datetime` datetime DEFAULT NULL,
  `status` varchar(30) NOT NULL,
  `base_price` decimal(12,2) DEFAULT NULL,
  `total_price` decimal(12,2) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `with_driver` bit(1) NOT NULL,
  `driver_id` int DEFAULT NULL,
  `purpose` enum('TRAVEL','WEDDING','BUSINESS','OTHER') DEFAULT NULL,
  `purpose_note` varchar(255) DEFAULT NULL,
  `pricing_mode` enum('PER_KM','PER_DAY','HYBRID_DAY_AND_KM') DEFAULT NULL,
  `estimated_km` decimal(10,2) DEFAULT NULL,
  `km_included` decimal(10,2) DEFAULT NULL,
  `price_per_km` decimal(10,2) DEFAULT NULL,
  `actual_km` decimal(10,2) DEFAULT NULL,
  `extra_km` decimal(10,2) NOT NULL DEFAULT 0.00,
  `km_fee` decimal(12,2) NOT NULL DEFAULT 0.00,
  `terms_accepted` bit(1) NOT NULL DEFAULT b'0',
  `car_id` int NOT NULL,
  `discount_id` int DEFAULT NULL,
  `user_id` int NOT NULL,
  PRIMARY KEY (`booking_id`),
  UNIQUE KEY `UKq97166k18hklq6ls46osbrftx` (`booking_code`),
  KEY `FKj1y19nc7wf0rdp24pyhomn7ck` (`car_id`),
  KEY `FKix2bmrtnqs9rddp40up5o0giu` (`discount_id`),
  KEY `FKeyog2oic85xg7hsu2je2lx3s6` (`user_id`),
  KEY `fk_bookings_driver` (`driver_id`),
  CONSTRAINT `FKeyog2oic85xg7hsu2je2lx3s6` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKix2bmrtnqs9rddp40up5o0giu` FOREIGN KEY (`discount_id`) REFERENCES `discounts` (`discount_id`),
  CONSTRAINT `FKj1y19nc7wf0rdp24pyhomn7ck` FOREIGN KEY (`car_id`) REFERENCES `cars` (`car_id`),
  CONSTRAINT `fk_bookings_driver` FOREIGN KEY (`driver_id`) REFERENCES `drivers` (`driver_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `audit_logs` (
  `id` int NOT NULL AUTO_INCREMENT,
  `action` varchar(100) NOT NULL,
  `admin_email` varchar(100) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `details` varchar(500) DEFAULT NULL,
  `target_id` varchar(50) DEFAULT NULL,
  `target_type` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `amenities` (
  `amenity_id` int NOT NULL AUTO_INCREMENT,
  `code` varchar(30) NOT NULL,
  `name` varchar(50) NOT NULL,
  `is_active` bit(1) NOT NULL DEFAULT b'1',
  PRIMARY KEY (`amenity_id`),
  UNIQUE KEY `uk_amenities_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `car_amenities` (
  `car_id` int NOT NULL,
  `amenity_id` int NOT NULL,
  PRIMARY KEY (`car_id`, `amenity_id`),
  CONSTRAINT `fk_car_amenities_car` FOREIGN KEY (`car_id`) REFERENCES `cars` (`car_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_car_amenities_amenity` FOREIGN KEY (`amenity_id`) REFERENCES `amenities` (`amenity_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `reviews` (
  `review_id` int NOT NULL AUTO_INCREMENT,
  `booking_id` int NOT NULL,
  `rating` tinyint NOT NULL,
  `comment` varchar(1000) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`review_id`),
  UNIQUE KEY `uk_reviews_booking` (`booking_id`),
  CONSTRAINT `chk_reviews_rating` CHECK (`rating` BETWEEN 1 AND 5),
  CONSTRAINT `fk_reviews_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `contact_messages` (
  `message_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `subject` varchar(150) DEFAULT NULL,
  `message` varchar(2000) NOT NULL,
  `created_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`message_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `subscribers` (
  `subscriber_id` int NOT NULL AUTO_INCREMENT,
  `email` varchar(100) NOT NULL,
  `created_at` datetime(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`subscriber_id`),
  UNIQUE KEY `uk_subscribers_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Dữ liệu mẫu
INSERT INTO amenities (code, name) VALUES
('DASH_CAMERA', 'Dash camera'),
('REVERSE_CAMERA', 'Reverse camera'),
('GPS', 'GPS navigation'),
('BLUETOOTH', 'Bluetooth'),
('USB_CHARGING', 'USB charging'),
('SUNROOF', 'Sunroof'),
('CHILD_SEAT', 'Child seat');

INSERT INTO users (user_id, role, full_name, email, phone_number, password_hash, is_active, email_verified, created_at) VALUES
(1, 'OWNER', 'Trần Chủ Xe', 'owner@demo.com', '0987654321', '$2y$10$NMnPRji7OJGYvBakWNeQ0ecHaPZpMia3A.qL2b.F6KmhKQ70nZX2O', 1, 1, NOW()),
(2, 'ADMIN', 'Quản trị viên', 'admin@iudrive.vn', '0900000000', '$2y$10$3mCs.XesHze8Dzg288vkq.h86tb8Um7Q/ahDkBjxVcxQ06NBIfH2C', 1, 1, NOW()),
(3, 'RENTER', 'Nguyễn Văn Demo', 'user@demo.com', '0912345678', '$2y$10$Q5sM0CW13eSGWSXgTCUHEOuU8xUATogYz.THXippGftaF6t44BpE6', 1, 1, NOW()),
(4, 'RENTER', 'Nguyễn Minh Anh', 'khach1@example.com', '0971187814', '$2y$10$4lvFjOeq3EriXUTex5s5NulK.EzvU2WRq52rNeuwySEFXRA6v3sMi', 1, 1, NOW()),
(5, 'RENTER', 'Trần Quốc Bảo', 'khach2@example.com', '0970469774', '$2y$10$QYxVgA6znMwRzacMSm6M1O79aq7PHlkYscxeIpW80ueX1kMXdOzJy', 1, 1, NOW()),
(6, 'RENTER', 'Lê Thị Hạnh', 'khach3@example.com', '0994513570', '$2y$10$7rjVEOm9GfAIWSh3zz8WO.M8743uSjCnLEzKiLcuq.1NcwM1vuQmO', 1, 1, NOW()),
(7, 'RENTER', 'Phạm Gia Huy', 'khach4@example.com', '0963530573', '$2y$10$9Ie6ibXcPZJ.kcKpva9dGuqjYSoOjmtWm4zJLh8rmdo3vszyyRMXy', 1, 1, NOW()),
(8, 'RENTER', 'Võ Thanh Tùng', 'khach5@example.com', '0975615161', '$2y$10$01289UvAyD5hWpdgz8.Xyeid4nhSgqDv/XnarohvxcPQ7B71DviBO', 1, 1, NOW()),
(9, 'RENTER', 'Đặng Ngọc Mai', 'khach6@example.com', '0938404815', '$2y$10$aLT7DYrPpRBBznDK2RCuru09RIQWFUTsV3YPxuHEoRq6x19GKBmiG', 1, 1, NOW()),
(10, 'RENTER', 'Bùi Hoàng Long', 'khach7@example.com', '0920132763', '$2y$10$74OMK0bx3Am5oi5SXjG0fuiBgdiQl8CyPdPxFkjYT4x2gdq.QN01q', 0, 1, NOW()),
(11, 'RENTER', 'Hoàng Khánh Linh', 'khach8@example.com', '0986715820', '$2y$10$/t8hcPC6ju6zoRKC4aqyKeqReQOaQUnTHMLy5yKGF5n9y4jK8XwxO', 1, 1, NOW());

INSERT INTO driver_licenses (user_id, license_number, license_class, issue_date, expiry_date, verification_status, verified_by) VALUES
(3, '790123456789', 'B2', CURDATE() - INTERVAL 700 DAY, CURDATE() + INTERVAL 3000 DAY, 'APPROVED', 2),
(4, '790045488107', 'B2', CURDATE() - INTERVAL 700 DAY, CURDATE() + INTERVAL 3000 DAY, 'APPROVED', 2),
(6, '790060544412', 'B2', CURDATE() - INTERVAL 700 DAY, CURDATE() + INTERVAL 3000 DAY, 'APPROVED', 2),
(8, '790015750789', 'B2', CURDATE() - INTERVAL 700 DAY, CURDATE() + INTERVAL 3000 DAY, 'APPROVED', 2),
(10, '790097918653', 'B2', CURDATE() - INTERVAL 700 DAY, CURDATE() + INTERVAL 3000 DAY, 'APPROVED', 2);

INSERT INTO cars (car_id, brand, model, year, seats, type, color, fuel, transmission, price_per_day, city, plate, driver_only, driver_fee, deposit, km_limit, image, status, is_new, created_at) VALUES
(1, 'Toyota', 'Vios', 2023, 4, 'sedan', 'white', 'gasoline', 'auto', 650000, 'Hà Nội', '30A-962.59', 0, 400000, 3000000, 300, '/cars/c1.jpg', 'ACTIVE', 1, NOW()),
(2, 'Hyundai', 'Accent', 2023, 4, 'sedan', 'red', 'gasoline', 'auto', 620000, 'TP. Hồ Chí Minh', '51K-216.47', 0, 400000, 3000000, 300, '/cars/c2.jpg', 'ACTIVE', 0, NOW()),
(3, 'Kia', 'K3', 2022, 4, 'sedan', 'silver', 'gasoline', 'auto', 720000, 'Đà Nẵng', '43B-310.31', 0, 400000, 3000000, 300, '/cars/c3.jpg', 'ACTIVE', 0, NOW()),
(4, 'Mazda', 'Mazda3', 2023, 4, 'sedan', 'navy', 'gasoline', 'auto', 820000, 'Hà Nội', '30A-423.94', 0, 400000, 3000000, 300, '/cars/c4.jpg', 'ACTIVE', 0, NOW()),
(5, 'Honda', 'City', 2023, 4, 'sedan', 'black', 'gasoline', 'auto', 740000, 'TP. Hồ Chí Minh', '51A-529.56', 0, 400000, 3000000, 300, '/cars/c5.jpg', 'ACTIVE', 0, NOW()),
(6, 'VinFast', 'VF 5 Plus', 2024, 4, 'suv', 'blue', 'electric', 'auto', 560000, 'Hà Nội', '30F-641.19', 0, 400000, 3000000, 300, '/cars/c6.jpg', 'ACTIVE', 1, NOW()),
(7, 'VinFast', 'VF 6', 2024, 4, 'suv', 'grey', 'electric', 'auto', 850000, 'TP. Hồ Chí Minh', '59A-686.62', 0, 400000, 3000000, 300, '/cars/c7.jpg', 'ACTIVE', 1, NOW()),
(8, 'Kia', 'Morning', 2022, 4, 'sedan', 'white', 'gasoline', 'manual', 450000, 'Nha Trang', '79C-135.24', 0, 400000, 3000000, 300, '/cars/c8.jpg', 'MAINTENANCE', 1, NOW()),
(9, 'Mitsubishi', 'Xpander', 2023, 7, 'mpv', 'silver', 'gasoline', 'auto', 920000, 'TP. Hồ Chí Minh', '51A-934.38', 0, 400000, 3000000, 300, '/cars/c9.jpg', 'ACTIVE', 0, NOW()),
(10, 'Toyota', 'Innova Cross', 2023, 7, 'mpv', 'white', 'gasoline', 'auto', 1150000, 'Hà Nội', '29A-753.17', 0, 400000, 5000000, 300, '/cars/c10.jpg', 'ACTIVE', 0, NOW()),
(11, 'Toyota', 'Fortuner', 2023, 7, 'suv', 'black', 'diesel', 'auto', 1500000, 'TP. Hồ Chí Minh', '59A-858.55', 0, 400000, 5000000, 300, '/cars/c11.jpg', 'ACTIVE', 0, NOW()),
(12, 'VinFast', 'VF 8', 2024, 7, 'suv', 'red', 'electric', 'auto', 1250000, 'Hà Nội', '30A-260.40', 0, 400000, 5000000, 300, '/cars/c12.jpg', 'ACTIVE', 1, NOW()),
(13, 'Kia', 'Carnival', 2023, 7, 'mpv', 'navy', 'diesel', 'auto', 2000000, 'Hà Nội', '30A-498.67', 0, 400000, 5000000, 300, '/cars/c13.jpg', 'ACTIVE', 0, NOW()),
(14, 'Hyundai', 'Santa Fe', 2023, 7, 'suv', 'brown', 'diesel', 'auto', 1400000, 'Đà Nẵng', '43B-127.66', 0, 400000, 5000000, 300, '/cars/c14.jpg', 'ACTIVE', 0, NOW()),
(15, 'Ford', 'Transit', 2022, 16, 'van', 'white', 'diesel', 'manual', 1800000, 'Hà Nội', '30A-612.54', 1, 0, 0, 200, '/cars/c15.jpg', 'ACTIVE', 1, NOW()),
(16, 'Hyundai', 'Solati', 2023, 16, 'van', 'silver', 'diesel', 'manual', 2200000, 'TP. Hồ Chí Minh', '51K-246.81', 1, 0, 0, 200, '/cars/c16.jpg', 'ACTIVE', 0, NOW()),
(17, 'Mercedes-Benz', 'Sprinter', 2023, 16, 'van', 'black', 'diesel', 'auto', 2800000, 'Đà Nẵng', '43B-649.31', 1, 0, 0, 200, '/cars/c17.jpg', 'ACTIVE', 0, NOW()),
(18, 'Hyundai', 'County', 2022, 29, 'minibus', 'white', 'diesel', 'manual', 3500000, 'Hà Nội', '30A-945.86', 1, 0, 0, 200, '/cars/c18.jpg', 'ACTIVE', 0, NOW()),
(19, 'Samco', 'Felix', 2023, 29, 'minibus', 'silver', 'diesel', 'manual', 3800000, 'TP. Hồ Chí Minh', '59A-950.52', 1, 0, 0, 200, '/cars/c19.jpg', 'ACTIVE', 0, NOW()),
(20, 'Hyundai', 'County Limousine', 2023, 29, 'minibus', 'navy', 'diesel', 'manual', 4500000, 'Đà Nẵng', '43B-144.86', 1, 0, 0, 200, '/cars/c20.jpg', 'ACTIVE', 0, NOW()),
(21, 'Hyundai', 'Universe', 2022, 45, 'bus', 'white', 'diesel', 'manual', 5500000, 'Hà Nội', '29A-294.81', 1, 0, 0, 200, '/cars/c21.jpg', 'ACTIVE', 0, NOW()),
(22, 'Thaco', 'TB120S', 2023, 45, 'bus', 'blue', 'diesel', 'manual', 6000000, 'TP. Hồ Chí Minh', '51A-442.11', 1, 0, 0, 200, '/cars/c22.jpg', 'ACTIVE', 1, NOW()),
(23, 'Samco', 'Primas', 2023, 45, 'bus', 'red', 'diesel', 'manual', 6500000, 'Đà Nẵng', '43A-315.52', 1, 0, 0, 200, '/cars/c23.jpg', 'ACTIVE', 0, NOW()),
(24, 'Hyundai', 'Universe Noble', 2024, 45, 'bus', 'silver', 'diesel', 'auto', 7000000, 'TP. Hồ Chí Minh', '59A-473.73', 1, 0, 0, 200, '/cars/c24.jpg', 'ACTIVE', 1, NOW());

-- Xe của chủ xe demo (owner@demo.com, user_id = 1); xe 5 và 22 có đơn đang chờ xác nhận
UPDATE cars SET owner_id = 1 WHERE car_id IN (5, 12, 22);

INSERT INTO discounts (discount_id, code, type, discount_value, max_discount, min_total, expires_at, usage_limit, used_count, active, description, created_at) VALUES
(1, 'SINHVIEN15', 'PERCENT', 15, 300000, 800000, CURDATE() + INTERVAL 120 DAY, 500, 86, 1, 'Giảm 15% cho sinh viên IU, tối đa 300k', NOW()),
(2, 'WELCOME10', 'PERCENT', 10, 200000, 500000, CURDATE() + INTERVAL 90 DAY, 1000, 241, 1, 'Giảm 10% cho khách mới, tối đa 200k', NOW()),
(3, 'WEEKEND100', 'FIXED', 100000, 0, 1000000, CURDATE() + INTERVAL 45 DAY, 300, 120, 1, 'Giảm 100k cho đơn từ 1 triệu', NOW()),
(4, 'DOAN500', 'FIXED', 500000, 0, 5000000, CURDATE() + INTERVAL 60 DAY, 100, 14, 1, 'Giảm 500k khi thuê xe 16-50 chỗ từ 5 triệu', NOW()),
(5, 'TET2024', 'PERCENT', 20, 500000, 1000000, CURDATE() - INTERVAL 30 DAY, 200, 200, 0, 'Khuyến mãi Tết (đã kết thúc)', NOW());

INSERT INTO bookings (booking_code, user_id, car_id, start_date, end_date, with_driver, pickup_location, total_price, discount_amount, final_price, payment_method, payment_status, status, extras, contact_name, contact_phone, contact_email, contact_license, created_at) VALUES
('IU1001', 5, 10, CURDATE() - INTERVAL 173 DAY, CURDATE() - INTERVAL 171 DAY, 0, 'Hà Nội', 2300000, 0, 2300000, 'MOMO', 'PAID', 'COMPLETED', NULL, 'Trần Quốc Bảo', '0970469774', 'khach2@example.com', NULL, CURDATE() - INTERVAL 179 DAY),
('IU1002', 11, 24, CURDATE() - INTERVAL 173 DAY, CURDATE() - INTERVAL 170 DAY, 1, 'TP. Hồ Chí Minh', 21240000, 0, 21240000, 'CASH', 'PAID', 'COMPLETED', 'insurance', 'Hoàng Khánh Linh', '0986715820', 'khach8@example.com', NULL, CURDATE() - INTERVAL 176 DAY),
('IU1003', 4, 11, CURDATE() - INTERVAL 167 DAY, CURDATE() - INTERVAL 162 DAY, 0, 'TP. Hồ Chí Minh', 7900000, 0, 7900000, 'CASH', 'PAID', 'COMPLETED', 'insurance', 'Nguyễn Minh Anh', '0971187814', 'khach1@example.com', '790045488107', CURDATE() - INTERVAL 173 DAY),
('IU1004', 6, 13, CURDATE() - INTERVAL 164 DAY, CURDATE() - INTERVAL 161 DAY, 1, 'Hà Nội', 7200000, 0, 7200000, 'MOMO', 'PAID', 'COMPLETED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 166 DAY),
('IU1005', 10, 6, CURDATE() - INTERVAL 163 DAY, CURDATE() - INTERVAL 160 DAY, 0, 'Hà Nội', 1680000, 0, 1680000, 'MOMO', 'PAID', 'COMPLETED', NULL, 'Bùi Hoàng Long', '0920132763', 'khach7@example.com', '790097918653', CURDATE() - INTERVAL 165 DAY),
('IU1006', 6, 1, CURDATE() - INTERVAL 161 DAY, CURDATE() - INTERVAL 156 DAY, 0, 'Hà Nội', 3650000, 0, 3650000, 'VNPAY', 'PAID', 'COMPLETED', 'insurance', 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 163 DAY),
('IU1007', 3, 3, CURDATE() - INTERVAL 156 DAY, CURDATE() - INTERVAL 151 DAY, 0, 'Đà Nẵng', 4000000, 0, 4000000, 'VNPAY', 'PAID', 'COMPLETED', 'insurance', 'Nguyễn Văn Demo', '0912345678', 'user@demo.com', '790123456789', CURDATE() - INTERVAL 161 DAY),
('IU1008', 8, 13, CURDATE() - INTERVAL 157 DAY, CURDATE() - INTERVAL 154 DAY, 0, 'Hà Nội', 6240000, 0, 6240000, 'VNPAY', 'PAID', 'COMPLETED', 'insurance', 'Võ Thanh Tùng', '0975615161', 'khach5@example.com', '790015750789', CURDATE() - INTERVAL 159 DAY),
('IU1009', 6, 15, CURDATE() - INTERVAL 156 DAY, CURDATE() - INTERVAL 153 DAY, 1, 'Hà Nội', 5400000, 0, 5400000, 'VNPAY', 'PAID', 'COMPLETED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 159 DAY),
('IU1010', 4, 9, CURDATE() - INTERVAL 149 DAY, CURDATE() - INTERVAL 146 DAY, 0, 'TP. Hồ Chí Minh', 3000000, 0, 3000000, 'CASH', 'PAID', 'COMPLETED', 'insurance', 'Nguyễn Minh Anh', '0971187814', 'khach1@example.com', '790045488107', CURDATE() - INTERVAL 154 DAY),
('IU1011', 3, 4, CURDATE() - INTERVAL 149 DAY, CURDATE() - INTERVAL 147 DAY, 0, 'Hà Nội', 1640000, 0, 1640000, 'VNPAY', 'PAID', 'COMPLETED', NULL, 'Nguyễn Văn Demo', '0912345678', 'user@demo.com', '790123456789', CURDATE() - INTERVAL 150 DAY),
('IU1012', 7, 8, CURDATE() - INTERVAL 142 DAY, CURDATE() - INTERVAL 138 DAY, 0, 'Nha Trang', 2120000, 0, 2120000, 'CASH', 'PAID', 'COMPLETED', 'insurance', 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 145 DAY),
('IU1013', 3, 13, CURDATE() - INTERVAL 135 DAY, CURDATE() - INTERVAL 133 DAY, 1, 'Hà Nội', 4800000, 0, 4800000, 'CASH', 'PAID', 'COMPLETED', NULL, 'Nguyễn Văn Demo', '0912345678', 'user@demo.com', '790123456789', CURDATE() - INTERVAL 141 DAY),
('IU1014', 6, 20, CURDATE() - INTERVAL 127 DAY, CURDATE() - INTERVAL 126 DAY, 1, 'Đà Nẵng', 4500000, 0, 4500000, 'VNPAY', 'PAID', 'COMPLETED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 133 DAY),
('IU1015', 9, 9, CURDATE() - INTERVAL 114 DAY, CURDATE() - INTERVAL 111 DAY, 0, 'TP. Hồ Chí Minh', 3000000, 0, 3000000, 'VNPAY', 'PAID', 'COMPLETED', 'insurance', 'Đặng Ngọc Mai', '0938404815', 'khach6@example.com', NULL, CURDATE() - INTERVAL 118 DAY),
('IU1016', 8, 24, CURDATE() - INTERVAL 114 DAY, CURDATE() - INTERVAL 111 DAY, 1, 'TP. Hồ Chí Minh', 21000000, 0, 21000000, 'CASH', 'PAID', 'COMPLETED', NULL, 'Võ Thanh Tùng', '0975615161', 'khach5@example.com', '790015750789', CURDATE() - INTERVAL 115 DAY),
('IU1017', 7, 10, CURDATE() - INTERVAL 111 DAY, CURDATE() - INTERVAL 109 DAY, 0, 'Hà Nội', 2300000, 0, 2300000, 'MOMO', 'PAID', 'COMPLETED', NULL, 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 114 DAY),
('IU1018', 7, 15, CURDATE() - INTERVAL 107 DAY, CURDATE() - INTERVAL 106 DAY, 1, 'Hà Nội', 1800000, 0, 1800000, 'MOMO', 'REFUNDED', 'CANCELLED', NULL, 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 113 DAY),
('IU1019', 7, 23, CURDATE() - INTERVAL 107 DAY, CURDATE() - INTERVAL 104 DAY, 1, 'Đà Nẵng', 19740000, 0, 19740000, 'BANK', 'PAID', 'COMPLETED', 'insurance', 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 111 DAY),
('IU1020', 6, 17, CURDATE() - INTERVAL 107 DAY, CURDATE() - INTERVAL 105 DAY, 1, 'Đà Nẵng', 5600000, 0, 5600000, 'BANK', 'REFUNDED', 'CANCELLED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 109 DAY),
('IU1021', 7, 13, CURDATE() - INTERVAL 103 DAY, CURDATE() - INTERVAL 98 DAY, 1, 'Hà Nội', 12000000, 0, 12000000, 'MOMO', 'REFUNDED', 'CANCELLED', NULL, 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 108 DAY),
('IU1022', 11, 11, CURDATE() - INTERVAL 104 DAY, CURDATE() - INTERVAL 102 DAY, 0, 'TP. Hồ Chí Minh', 3160000, 0, 3160000, 'MOMO', 'REFUNDED', 'CANCELLED', 'insurance', 'Hoàng Khánh Linh', '0986715820', 'khach8@example.com', NULL, CURDATE() - INTERVAL 107 DAY),
('IU1023', 4, 19, CURDATE() - INTERVAL 98 DAY, CURDATE() - INTERVAL 95 DAY, 1, 'TP. Hồ Chí Minh', 11640000, 0, 11640000, 'VNPAY', 'PAID', 'COMPLETED', 'insurance', 'Nguyễn Minh Anh', '0971187814', 'khach1@example.com', '790045488107', CURDATE() - INTERVAL 102 DAY),
('IU1024', 6, 1, CURDATE() - INTERVAL 96 DAY, CURDATE() - INTERVAL 94 DAY, 0, 'Hà Nội', 1300000, 0, 1300000, 'BANK', 'PAID', 'COMPLETED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 101 DAY),
('IU1025', 6, 23, CURDATE() - INTERVAL 93 DAY, CURDATE() - INTERVAL 92 DAY, 1, 'Đà Nẵng', 6580000, 0, 6580000, 'BANK', 'PAID', 'COMPLETED', 'insurance', 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 99 DAY),
('IU1026', 10, 20, CURDATE() - INTERVAL 87 DAY, CURDATE() - INTERVAL 85 DAY, 1, 'Đà Nẵng', 9000000, 0, 9000000, 'BANK', 'PAID', 'COMPLETED', NULL, 'Bùi Hoàng Long', '0920132763', 'khach7@example.com', '790097918653', CURDATE() - INTERVAL 92 DAY),
('IU1027', 7, 7, CURDATE() - INTERVAL 89 DAY, CURDATE() - INTERVAL 86 DAY, 0, 'TP. Hồ Chí Minh', 2550000, 0, 2550000, 'CASH', 'PAID', 'COMPLETED', NULL, 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 90 DAY),
('IU1028', 11, 6, CURDATE() - INTERVAL 70 DAY, CURDATE() - INTERVAL 68 DAY, 1, 'Hà Nội', 1920000, 0, 1920000, 'MOMO', 'PAID', 'COMPLETED', NULL, 'Hoàng Khánh Linh', '0986715820', 'khach8@example.com', NULL, CURDATE() - INTERVAL 76 DAY),
('IU1029', 5, 4, CURDATE() - INTERVAL 69 DAY, CURDATE() - INTERVAL 65 DAY, 0, 'Hà Nội', 3600000, 0, 3600000, 'MOMO', 'PAID', 'COMPLETED', 'insurance', 'Trần Quốc Bảo', '0970469774', 'khach2@example.com', NULL, CURDATE() - INTERVAL 70 DAY),
('IU1030', 7, 20, CURDATE() - INTERVAL 50 DAY, CURDATE() - INTERVAL 49 DAY, 1, 'Đà Nẵng', 4580000, 0, 4580000, 'MOMO', 'PAID', 'COMPLETED', 'insurance', 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 55 DAY),
('IU1031', 5, 16, CURDATE() - INTERVAL 45 DAY, CURDATE() - INTERVAL 42 DAY, 1, 'TP. Hồ Chí Minh', 6600000, 0, 6600000, 'VNPAY', 'PAID', 'COMPLETED', NULL, 'Trần Quốc Bảo', '0970469774', 'khach2@example.com', NULL, CURDATE() - INTERVAL 46 DAY),
('IU1032', 6, 12, CURDATE() - INTERVAL 36 DAY, CURDATE() - INTERVAL 32 DAY, 1, 'Hà Nội', 6600000, 0, 6600000, 'VNPAY', 'PAID', 'COMPLETED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 41 DAY),
('IU1033', 11, 12, CURDATE() - INTERVAL 37 DAY, CURDATE() - INTERVAL 33 DAY, 0, 'Hà Nội', 5000000, 0, 5000000, 'CASH', 'PAID', 'COMPLETED', NULL, 'Hoàng Khánh Linh', '0986715820', 'khach8@example.com', NULL, CURDATE() - INTERVAL 40 DAY),
('IU1034', 5, 9, CURDATE() - INTERVAL 27 DAY, CURDATE() - INTERVAL 24 DAY, 1, 'TP. Hồ Chí Minh', 3960000, 0, 3960000, 'BANK', 'PAID', 'COMPLETED', NULL, 'Trần Quốc Bảo', '0970469774', 'khach2@example.com', NULL, CURDATE() - INTERVAL 33 DAY),
('IU1035', 5, 13, CURDATE() - INTERVAL 29 DAY, CURDATE() - INTERVAL 27 DAY, 0, 'Hà Nội', 4160000, 0, 4160000, 'MOMO', 'PAID', 'COMPLETED', 'insurance', 'Trần Quốc Bảo', '0970469774', 'khach2@example.com', NULL, CURDATE() - INTERVAL 32 DAY),
('IU1036', 7, 19, CURDATE() - INTERVAL 23 DAY, CURDATE() - INTERVAL 21 DAY, 1, 'TP. Hồ Chí Minh', 7600000, 0, 7600000, 'BANK', 'PAID', 'COMPLETED', NULL, 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 26 DAY),
('IU1037', 4, 3, CURDATE() - INTERVAL 21 DAY, CURDATE() - INTERVAL 20 DAY, 0, 'Đà Nẵng', 720000, 0, 720000, 'CASH', 'REFUNDED', 'CANCELLED', NULL, 'Nguyễn Minh Anh', '0971187814', 'khach1@example.com', '790045488107', CURDATE() - INTERVAL 23 DAY),
('IU1038', 7, 15, CURDATE() - INTERVAL 7 DAY, CURDATE() - INTERVAL 5 DAY, 1, 'Hà Nội', 3760000, 0, 3760000, 'VNPAY', 'PAID', 'COMPLETED', 'insurance', 'Phạm Gia Huy', '0963530573', 'khach4@example.com', NULL, CURDATE() - INTERVAL 11 DAY),
('IU1039', 4, 14, CURDATE() - INTERVAL 1 DAY, CURDATE() + INTERVAL 3 DAY, 0, 'Đà Nẵng', 5920000, 0, 5920000, 'BANK', 'PAID', 'ONGOING', 'insurance', 'Nguyễn Minh Anh', '0971187814', 'khach1@example.com', '790045488107', CURDATE() - INTERVAL 2 DAY),
('IU1040', 6, 13, CURDATE() + INTERVAL 0 DAY, CURDATE() + INTERVAL 1 DAY, 0, 'Hà Nội', 2080000, 0, 2080000, 'BANK', 'PAID', 'ONGOING', 'insurance', 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() - INTERVAL 2 DAY),
('IU1041', 5, 8, CURDATE() + INTERVAL 1 DAY, CURDATE() + INTERVAL 6 DAY, 0, 'Nha Trang', 2250000, 0, 2250000, 'VNPAY', 'PAID', 'CONFIRMED', NULL, 'Trần Quốc Bảo', '0970469774', 'khach2@example.com', NULL, CURDATE() + INTERVAL 0 DAY),
('IU1042', 9, 4, CURDATE() + INTERVAL 6 DAY, CURDATE() + INTERVAL 8 DAY, 0, 'Hà Nội', 1800000, 0, 1800000, 'CASH', 'UNPAID', 'CONFIRMED', 'insurance', 'Đặng Ngọc Mai', '0938404815', 'khach6@example.com', NULL, CURDATE() + INTERVAL 1 DAY),
('IU1043', 8, 5, CURDATE() + INTERVAL 12 DAY, CURDATE() + INTERVAL 14 DAY, 0, 'TP. Hồ Chí Minh', 1480000, 0, 1480000, 'VNPAY', 'UNPAID', 'PENDING', NULL, 'Võ Thanh Tùng', '0975615161', 'khach5@example.com', '790015750789', CURDATE() + INTERVAL 7 DAY),
('IU1044', 6, 17, CURDATE() + INTERVAL 13 DAY, CURDATE() + INTERVAL 16 DAY, 1, 'Đà Nẵng', 8400000, 0, 8400000, 'VNPAY', 'PAID', 'CONFIRMED', NULL, 'Lê Thị Hạnh', '0994513570', 'khach3@example.com', '790060544412', CURDATE() + INTERVAL 8 DAY),
('IU1045', 11, 7, CURDATE() + INTERVAL 14 DAY, CURDATE() + INTERVAL 16 DAY, 0, 'TP. Hồ Chí Minh', 1860000, 0, 1860000, 'VNPAY', 'PAID', 'CONFIRMED', 'insurance', 'Hoàng Khánh Linh', '0986715820', 'khach8@example.com', NULL, CURDATE() + INTERVAL 8 DAY),
('IU1046', 10, 22, CURDATE() + INTERVAL 16 DAY, CURDATE() + INTERVAL 18 DAY, 1, 'TP. Hồ Chí Minh', 12160000, 0, 12160000, 'VNPAY', 'UNPAID', 'PENDING', 'insurance', 'Bùi Hoàng Long', '0920132763', 'khach7@example.com', '790097918653', CURDATE() + INTERVAL 13 DAY);