-- E-Services (KT_ES_005) MySQL Schema & Seed Data
CREATE DATABASE IF NOT EXISTS e_services_db;
USE e_services_db;

CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    location VARCHAR(100) NOT NULL,
    role ENUM('ADMIN', 'USER') NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS categories (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS services (
    id INT AUTO_INCREMENT PRIMARY KEY,
    category_id INT NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    provider_name VARCHAR(120) NOT NULL,
    provider_contact VARCHAR(80) NOT NULL,
    cost DECIMAL(10, 2) NOT NULL,
    quality_tier ENUM('BASIC', 'STANDARD', 'PREMIUM') NOT NULL DEFAULT 'STANDARD',
    location VARCHAR(100) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS orders (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    service_id INT NOT NULL,
    order_type ENUM('ORDER', 'CONTACT_REQUEST') NOT NULL DEFAULT 'ORDER',
    notes VARCHAR(500),
    status ENUM('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS feedbacks (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    service_id INT NOT NULL,
    comment TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ratings (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    service_id INT NOT NULL,
    score TINYINT NOT NULL CHECK (score BETWEEN 1 AND 5),
    review VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY unique_user_service_rating (user_id, service_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);

-- Seed Users (SHA-256 of 'admin123' and 'user123')
INSERT IGNORE INTO users (full_name, email, password_hash, phone, location, role) VALUES
('System Admin', 'admin@eservices.com', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', '9000000001', 'Bengaluru', 'ADMIN'),
('Rahul Sharma', 'rahul@example.com', 'e606e38b0d8c19b24cf0ee3808183162ea7cd63ff7912dbb22b5e803286b4446', '9876543210', 'Bengaluru', 'USER');

-- Seed Categories from KT_ES_005 specification
INSERT IGNORE INTO categories (name, description) VALUES
('Electrical', 'Wiring, MCB panels, inverter installation, and electrical repairs'),
('Electronics', 'TV, AC, refrigerator, and home appliance servicing'),
('Civil Works', 'Masonry, tiling, waterproofing, and structural renovation'),
('Carpentry Works', 'Custom furniture, door/window repair, and woodwork'),
('Sanitary Works', 'Plumbing, pipe fitting, bathroom fixtures, and drainage'),
('Software', 'OS installation, website setup, networking, and IT support'),
('Hardware', 'PC/laptop repair, SSD upgrades, and peripheral setup'),
('Interior Decorators', 'Modular kitchen, false ceiling, painting, and space design');

-- Seed Services
INSERT IGNORE INTO services (category_id, title, description, provider_name, provider_contact, cost, quality_tier, location) VALUES
(1, 'Home Wiring & MCB Setup', 'Complete 2BHK/3BHK electrical rewiring and safety MCB panel installation.', 'VoltCare Solutions', '9845011122', 2500.00, 'PREMIUM', 'Bengaluru'),
(1, 'Ceiling Fan & Light Fitting', 'Quick installation and fault repair for fans and LED fixtures.', 'SparkFix Electricians', '9845011133', 450.00, 'BASIC', 'Mumbai'),
(2, 'Split AC Deep Cleaning & Gas Refill', 'Foam jet cleaning, leak check, and R32 refrigerant top-up.', 'CoolTech Electronics', '9845022211', 1499.00, 'STANDARD', 'Bengaluru'),
(2, 'LED TV & Microwave Repair', 'Board-level diagnostics and component replacement with warranty.', 'Metro Appliance Care', '9845022244', 850.00, 'STANDARD', 'Delhi'),
(3, 'Terrace Waterproofing & Grouting', 'Elastomeric chemical coating to stop roof seepage.', 'BuildRight Civil', '9845033311', 8500.00, 'PREMIUM', 'Pune'),
(3, 'Bathroom Tile Replacement', 'Anti-skid ceramic tile laying and epoxy grouting.', 'SolidBase Contractors', '9845033322', 3200.00, 'STANDARD', 'Bengaluru'),
(4, 'Modular Wardrobe Repair & Hinges', 'Soft-close hinge replacement, sliding channel alignment.', 'WoodCraft Studio', '9845044411', 900.00, 'STANDARD', 'Hyderabad'),
(4, 'Custom Teak Main Door Polish', 'Sanding and melamine matte polish for wooden doors.', 'Heritage Carpenters', '9845044422', 2200.00, 'PREMIUM', 'Chennai'),
(5, 'Concealed Pipe Leak Detection & Fix', 'Thermal leak detection and CPVC pipe joint repair.', 'FlowMaster Plumbing', '9845055511', 1200.00, 'STANDARD', 'Bengaluru'),
(5, 'Tap, Sink & Commode Installation', 'Sanitaryware fitting and drainage sealing.', 'AquaCare Sanitary', '9845055522', 650.00, 'BASIC', 'Mumbai'),
(6, 'Home Wi-Fi Mesh & Firewall Setup', 'Router configuration, dual-band mesh, and parental controls.', 'NetPulse IT', '9845066611', 1100.00, 'STANDARD', 'Bengaluru'),
(6, 'Small Business Portfolio Website', 'Responsive website setup with contact form and SEO basics.', 'CodeCraft Labs', '9845066622', 6000.00, 'PREMIUM', 'Delhi'),
(7, 'Laptop SSD & RAM Upgrade', 'NVMe SSD cloning, RAM upgrade, and thermal paste repasting.', 'ByteFix Hardware', '9845077711', 750.00, 'STANDARD', 'Pune'),
(7, 'Desktop Custom PC Assembly', 'Workstation/gaming PC assembly and cable management.', 'SiliconHub', '9845077722', 1500.00, 'PREMIUM', 'Bengaluru'),
(8, '2BHK False Ceiling & Cove Lighting', 'Gypsum board ceiling design with warm LED strips.', 'Aura Interiors', '9845088811', 18000.00, 'PREMIUM', 'Bengaluru'),
(8, 'Living Room Accent Wall Painting', 'Royal emulsion texture finish with primer coat.', 'ColorSpace Decor', '9845088822', 3500.00, 'STANDARD', 'Hyderabad');
