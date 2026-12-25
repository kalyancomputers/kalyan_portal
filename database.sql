-- Run once in MySQL Workbench as root. Put your own password before running,
-- and do not save the password back into this file.
CREATE DATABASE kalyan_portal CHARACTER SET utf8mb4;
CREATE USER 'kc'@'localhost' IDENTIFIED BY 'change-this-password';
GRANT ALL PRIVILEGES ON kalyan_portal.* TO 'kc'@'localhost';
