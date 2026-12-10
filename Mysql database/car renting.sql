CREATE DATABASE IF NOT EXISTS car_renting
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE car_renting;

-- 1. Users Table (Ready for Login / Sign-up)
CREATE TABLE users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    phone_number VARCHAR(20) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL, -- Store bcrypt/Argon2 hash here later
    role ENUM('ADMIN', 'RENTER', 'OWNER') NOT NULL DEFAULT 'RENTER',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE, -- Useful for future sign-up flow
    last_login DATETIME NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Driver's Licenses (Mandatory for Renters)
CREATE TABLE driver_licenses (
    license_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL UNIQUE,
    license_number VARCHAR(50) NOT NULL UNIQUE,
    license_class VARCHAR(10) NOT NULL, -- e.g., B1, B2, D (needed for 16-seaters)
    issue_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    verification_status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    verified_by INT NULL, -- Admin who approved it
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (verified_by) REFERENCES users(user_id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 3. Cars Table (owner_id nullable for unassigned / standalone cars)
CREATE TABLE cars (
    car_id INT AUTO_INCREMENT PRIMARY KEY,
    owner_id INT NULL, -- NULL = unassigned / standalone car
    license_plate VARCHAR(20) NOT NULL UNIQUE,
    brand VARCHAR(50) NOT NULL,
    model VARCHAR(50) NOT NULL,
    seat_capacity ENUM('4', '6', '7', '16') NOT NULL,
    fuel_type ENUM('GASOLINE', 'DIESEL', 'ELECTRIC', 'HYBRID') NOT NULL,
    price_per_day DECIMAL(12, 2) NOT NULL,
    price_per_km DECIMAL(10, 2) NOT NULL,
    status ENUM('AVAILABLE', 'RENTED', 'MAINTENANCE', 'INACTIVE') NOT NULL DEFAULT 'AVAILABLE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cars_owner FOREIGN KEY (owner_id) REFERENCES users(user_id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 4. Discounts / Promo Codes
CREATE TABLE discounts (
    discount_id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    discount_type ENUM('PERCENTAGE', 'FIXED') NOT NULL,
    discount_value DECIMAL(10, 2) NOT NULL,
    min_total DECIMAL(12, 2) NULL,     -- NULL = no minimum
    max_discount DECIMAL(12, 2) NULL,  -- cap for PERCENTAGE; NULL = no cap
    usage_limit INT NULL,              -- NULL = unlimited
    used INT NOT NULL DEFAULT 0,       -- current usage count
    valid_from DATETIME NOT NULL,
    valid_to DATETIME NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

-- 5. Drivers Table (2C - Chauffeur / Assigned Drivers)
CREATE TABLE drivers (
    driver_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    phone_number VARCHAR(20) NOT NULL UNIQUE,
    license_number VARCHAR(50) NOT NULL UNIQUE,
    license_class VARCHAR(10) NOT NULL, -- e.g., B2, D (needed for 16-seaters)
    license_expiry_date DATE NOT NULL,
    fee_per_day DECIMAL(12, 2) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 6. Bookings / Rentals Table (includes kilometre fields + optional driver_id)
CREATE TABLE bookings (
    booking_id INT AUTO_INCREMENT PRIMARY KEY,
    renter_id INT NOT NULL,
    car_id INT NOT NULL,
    discount_id INT NULL,
    driver_id INT NULL,
    purpose ENUM('TRAVEL', 'WEDDING', 'BUSINESS', 'OTHER') NOT NULL,
    purpose_note VARCHAR(255) NULL,
    pricing_mode ENUM('PER_KM', 'PER_DAY', 'HYBRID_DAY_AND_KM') NOT NULL,
    start_datetime DATETIME NOT NULL,
    end_datetime DATETIME NOT NULL,
    estimated_km DECIMAL(10, 2) NULL,
    km_included DECIMAL(10, 2) NULL, -- Free km allowance; NULL = undefined, 0 = none
    price_per_km DECIMAL(10, 2) NULL, -- Per-km rate snapshot at booking time
    actual_km DECIMAL(10, 2) NULL,
    extra_km DECIMAL(10, 2) NOT NULL DEFAULT 0.00, -- GREATEST(actual_km - km_included, 0)
    km_fee DECIMAL(12, 2) NOT NULL DEFAULT 0.00, -- extra_km * price_per_km
    base_price DECIMAL(12, 2) NOT NULL,
    discount_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    total_price DECIMAL(12, 2) NOT NULL,
    -- Fuel, repairs, and extra fees are explicitly excluded from platform billing
    terms_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    status ENUM('PENDING', 'CONFIRMED', 'ONGOING', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (renter_id) REFERENCES users(user_id) ON DELETE RESTRICT,
    FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE RESTRICT,
    FOREIGN KEY (discount_id) REFERENCES discounts(discount_id) ON DELETE SET NULL,
    CONSTRAINT fk_bookings_driver FOREIGN KEY (driver_id) REFERENCES drivers(driver_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- 7. Amenities & Car Amenities Join Table (2A)
CREATE TABLE amenities (
    amenity_id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(50) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE car_amenities (
    car_id INT NOT NULL,
    amenity_id INT NOT NULL,
    PRIMARY KEY (car_id, amenity_id),
    FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE CASCADE,
    FOREIGN KEY (amenity_id) REFERENCES amenities(amenity_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

INSERT INTO amenities (code, name) VALUES
    ('DASH_CAMERA', 'Dash camera'),
    ('REVERSE_CAMERA', 'Reverse camera'),
    ('GPS', 'GPS navigation'),
    ('BLUETOOTH', 'Bluetooth'),
    ('USB_CHARGING', 'USB charging'),
    ('SUNROOF', 'Sunroof'),
    ('CHILD_SEAT', 'Child seat');

-- 8. Reviews Table (2B - One review per booking)
CREATE TABLE reviews (
    review_id INT AUTO_INCREMENT PRIMARY KEY,
    booking_id INT NOT NULL UNIQUE, -- one review per booking
    rating TINYINT NOT NULL,
    comment VARCHAR(1000) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    FOREIGN KEY (booking_id) REFERENCES bookings(booking_id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 9. Contact form submissions
CREATE TABLE IF NOT EXISTS contact_messages (
    message_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL,
    subject VARCHAR(150) NULL,
    message VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 10. Newsletter subscribers
CREATE TABLE IF NOT EXISTS subscribers (
    subscriber_id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;