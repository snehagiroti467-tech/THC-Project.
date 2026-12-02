-- ============================================================================
-- Tele Health Connect (Project J23) - Sample Seed Data for MySQL 8.0
-- Note: Default Spring Boot DataInitializer also seeds these idempotently on startup.
-- Demo password for all seeded accounts below: "ThcDemo@2026"
-- ============================================================================

USE telehealth_connect;

INSERT IGNORE INTO fee_policies (policy_name, tax_rate_percent, service_charge_flat, min_consultation_fee, max_consultation_fee, is_active)
VALUES ('Default Telehealth Policy 2026', 5.00, 25.00, 100.00, 10000.00, TRUE);
