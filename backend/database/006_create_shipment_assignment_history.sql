
USE transformatives_secure;

CREATE TABLE IF NOT EXISTS shipment_assignment_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tracking_number VARCHAR(24) NOT NULL,
    courier_username VARCHAR(100) NOT NULL,
    assigned_by VARCHAR(100) NOT NULL,
    assigned_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
);
