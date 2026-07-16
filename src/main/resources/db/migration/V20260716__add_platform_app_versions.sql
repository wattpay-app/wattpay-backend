ALTER TABLE app_versions
    ADD COLUMN IF NOT EXISTS android_latest_version VARCHAR(255),
    ADD COLUMN IF NOT EXISTS ios_latest_version VARCHAR(255);

UPDATE app_versions
SET android_latest_version = COALESCE(android_latest_version, latest_version),
    ios_latest_version = COALESCE(ios_latest_version, latest_version)
WHERE latest_version IS NOT NULL;
