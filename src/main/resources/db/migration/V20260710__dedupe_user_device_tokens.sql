DELETE FROM user_device_tokens
WHERE id IN (
  SELECT id
  FROM (
    SELECT
      id,
      ROW_NUMBER() OVER (
        PARTITION BY user_id
        ORDER BY COALESCE(last_used_at, created_at) DESC NULLS LAST, id DESC
      ) AS row_number
    FROM user_device_tokens
  ) ranked_tokens
  WHERE ranked_tokens.row_number > 1
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_user_device_tokens_user_id
ON user_device_tokens (user_id);
