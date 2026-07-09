ALTER TABLE users ADD COLUMN IF NOT EXISTS kyc_tier VARCHAR(20) DEFAULT 'TIER_1';
ALTER TABLE users ADD COLUMN IF NOT EXISTS kyc_status VARCHAR(20) DEFAULT 'PENDING';
ALTER TABLE users ADD COLUMN IF NOT EXISTS nin_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS bvn_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS address_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS selfie_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS id_document_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS proof_of_address_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS compliance_approved BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS tier_updated_at TIMESTAMP;

UPDATE users
SET
  nin_verified = COALESCE(nin_verified, FALSE) OR (nin IS NOT NULL AND nin <> ''),
  bvn_verified = COALESCE(bvn_verified, FALSE) OR (bvn IS NOT NULL AND bvn <> ''),
  kyc_tier = CASE
    WHEN (nin IS NOT NULL AND nin <> '') OR (bvn IS NOT NULL AND bvn <> '') THEN 'TIER_2'
    ELSE 'TIER_1'
  END,
  kyc_status = CASE
    WHEN (nin IS NOT NULL AND nin <> '') OR (bvn IS NOT NULL AND bvn <> '') THEN 'VERIFIED'
    ELSE 'PENDING'
  END,
  tier_updated_at = COALESCE(tier_updated_at, CURRENT_TIMESTAMP)
WHERE kyc_tier IS NULL
   OR kyc_status IS NULL
   OR tier_updated_at IS NULL
   OR ((nin IS NOT NULL AND nin <> '') OR (bvn IS NOT NULL AND bvn <> ''));
