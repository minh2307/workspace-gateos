CREATE TABLE employee_park_assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    park_id BIGINT NOT NULL,
    assignment_role VARCHAR(50) NOT NULL DEFAULT 'STAFF',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    assigned_from DATETIME(6) NOT NULL,
    assigned_until DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_employee_park_assignment_employee
        FOREIGN KEY (employee_id) REFERENCES employees(id),
    CONSTRAINT fk_employee_park_assignment_park
        FOREIGN KEY (park_id) REFERENCES parks(id),
    CONSTRAINT uk_employee_park_assignment_period
        UNIQUE (employee_id, park_id, assigned_from),
    INDEX idx_employee_park_assignment_employee (employee_id),
    INDEX idx_employee_park_assignment_park (park_id),
    INDEX idx_employee_park_assignment_active (employee_id, park_id, status, assigned_from, assigned_until)
) ENGINE=InnoDB;
