CREATE TABLE sys_role (
    code VARCHAR(32) PRIMARY KEY
);
CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(40) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role_code VARCHAR(32) NOT NULL,
    FOREIGN KEY (role_code) REFERENCES sys_role(code)
);
CREATE TABLE sys_role_permission (
    role_code VARCHAR(32) NOT NULL,
    permission VARCHAR(64) NOT NULL,
    PRIMARY KEY (role_code, permission),
    FOREIGN KEY (role_code) REFERENCES sys_role(code)
);
INSERT INTO sys_role VALUES ('ADMIN'), ('STAFF');
INSERT INTO sys_role_permission VALUES
    ('ADMIN','user:manage'), ('ADMIN','warehouse:read'), ('ADMIN','warehouse:write'),
    ('STAFF','warehouse:read');
