-- Existing user-created tables; preserve records and identifiers.
ALTER TABLE log_promot MODIFY promot_content MEDIUMTEXT CHARACTER SET utf8mb4,
  MODIFY model_reply MEDIUMTEXT CHARACTER SET utf8mb4;
