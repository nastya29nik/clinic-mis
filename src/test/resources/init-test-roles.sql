DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'clinic_admin') THEN
CREATE ROLE clinic_admin WITH LOGIN SUPERUSER PASSWORD 'clinic_admin_dev_pass';
END IF;
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'clinic_app_user') THEN
CREATE ROLE clinic_app_user WITH LOGIN PASSWORD 'clinic_app_dev_pass';
END IF;
END $$;