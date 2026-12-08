-- Milestone 1 deliverable: procurement database schema (MySQL 8)
-- NOTE: the application creates these tables automatically through Hibernate
-- (spring.jpa.hibernate.ddl-auto=update). This script is for documentation / manual setup.

CREATE DATABASE IF NOT EXISTS procurement_db;
USE procurement_db;

CREATE TABLE departments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE categories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  email VARCHAR(255) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  role ENUM('EMPLOYEE','MANAGER','FINANCE','ADMIN') NOT NULL,
  department_id BIGINT,
  FOREIGN KEY (department_id) REFERENCES departments(id)
);

CREATE TABLE suppliers (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  email VARCHAR(255) NOT NULL UNIQUE,
  phone VARCHAR(255),
  address VARCHAR(255),
  tax_number VARCHAR(255) NOT NULL UNIQUE,
  status ENUM('PENDING','APPROVED','BLOCKED'),
  rating DOUBLE DEFAULT 0,
  created_at DATETIME
);

CREATE TABLE purchase_requisitions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  pr_number VARCHAR(255),
  title VARCHAR(255),
  description VARCHAR(1000),
  requester_id BIGINT,
  department_id BIGINT,
  category_id BIGINT,
  supplier_id BIGINT,
  total_amount DECIMAL(38,2),
  status ENUM('DRAFT','PENDING_APPROVAL','APPROVED','REJECTED'),
  current_level INT,
  created_at DATETIME,
  FOREIGN KEY (requester_id) REFERENCES users(id),
  FOREIGN KEY (department_id) REFERENCES departments(id),
  FOREIGN KEY (category_id) REFERENCES categories(id),
  FOREIGN KEY (supplier_id) REFERENCES suppliers(id)
);

CREATE TABLE requisition_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  item_name VARCHAR(255),
  quantity INT NOT NULL,
  unit_price DECIMAL(38,2),
  requisition_id BIGINT,
  FOREIGN KEY (requisition_id) REFERENCES purchase_requisitions(id)
);

CREATE TABLE approval_steps (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  level INT NOT NULL,
  approver_role ENUM('EMPLOYEE','MANAGER','FINANCE','ADMIN'),
  status ENUM('WAITING','APPROVED','REJECTED'),
  approved_by_id BIGINT,
  comments VARCHAR(255),
  acted_at DATETIME,
  requisition_id BIGINT,
  FOREIGN KEY (approved_by_id) REFERENCES users(id),
  FOREIGN KEY (requisition_id) REFERENCES purchase_requisitions(id)
);

-- ===== Milestone 3 and 4 tables =====
CREATE TABLE purchase_orders (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  po_number VARCHAR(255),
  requisition_id BIGINT UNIQUE,
  supplier_id BIGINT,
  created_by_id BIGINT,
  total_amount DECIMAL(38,2),
  status ENUM('CREATED','SENT','PARTIALLY_RECEIVED','COMPLETED','CANCELLED'),
  expected_delivery DATE,
  created_at DATETIME,
  FOREIGN KEY (requisition_id) REFERENCES purchase_requisitions(id),
  FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
  FOREIGN KEY (created_by_id) REFERENCES users(id)
);

CREATE TABLE purchase_order_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  item_name VARCHAR(255),
  quantity INT NOT NULL,
  unit_price DECIMAL(38,2),
  received_quantity INT NOT NULL DEFAULT 0,
  purchase_order_id BIGINT,
  FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id)
);

CREATE TABLE audit_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  performed_by VARCHAR(255),
  action VARCHAR(255),
  entity_type VARCHAR(255),
  entity_id BIGINT,
  details VARCHAR(500),
  created_at DATETIME
);
