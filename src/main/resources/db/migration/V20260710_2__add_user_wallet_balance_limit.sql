ALTER TABLE users
ADD COLUMN IF NOT EXISTS wallet_balance_limit NUMERIC(19, 2);
