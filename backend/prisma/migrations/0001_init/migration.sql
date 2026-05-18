-- Reechi initial schema
-- Postgres 16+
-- Idempotent where reasonable; safe to re-run on a fresh database.

-- ─────────────────────────────────────────────────────────────────────────────
-- Extensions
-- ─────────────────────────────────────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS citext;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- ─────────────────────────────────────────────────────────────────────────────
-- updated_at trigger helper
-- ─────────────────────────────────────────────────────────────────────────────
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
  NEW.updated_at = NOW();
  RETURN NEW;
END $$ LANGUAGE plpgsql;

-- ─────────────────────────────────────────────────────────────────────────────
-- Auth & user
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE users (
  id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  firebase_uid    TEXT        UNIQUE NOT NULL,
  username        CITEXT      UNIQUE NOT NULL CHECK (length(username) BETWEEN 3 AND 20),
  phone_e164      TEXT        UNIQUE,
  email           CITEXT      UNIQUE,
  display_name    TEXT        NOT NULL,
  avatar_url      TEXT,
  bio             TEXT        CHECK (bio IS NULL OR length(bio) <= 200),
  gender          TEXT        CHECK (gender IN ('male','female','other','undisclosed')),
  dob             DATE,
  language        TEXT        NOT NULL DEFAULT 'en',
  country_code    CHAR(2)     NOT NULL DEFAULT 'IN',
  status          TEXT        NOT NULL DEFAULT 'active'
                              CHECK (status IN ('active','suspended','banned','deleted')),
  is_verified     BOOLEAN     NOT NULL DEFAULT FALSE,
  is_creator      BOOLEAN     NOT NULL DEFAULT FALSE,
  last_seen_at    TIMESTAMPTZ,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at      TIMESTAMPTZ
);
CREATE INDEX idx_users_username_trgm ON users USING gin (username gin_trgm_ops);
CREATE INDEX idx_users_active        ON users (created_at) WHERE deleted_at IS NULL;
CREATE TRIGGER trg_users_updated_at BEFORE UPDATE ON users
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE user_sessions (
  id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  device_id       TEXT        NOT NULL,
  device_model    TEXT,
  os              TEXT,
  app_version     TEXT,
  fcm_token       TEXT,
  refresh_hash    TEXT        NOT NULL,
  ip              INET,
  last_active_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  expires_at      TIMESTAMPTZ NOT NULL,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (user_id, device_id)
);
CREATE INDEX idx_user_sessions_user ON user_sessions (user_id);

CREATE TABLE interests (
  id        SMALLSERIAL PRIMARY KEY,
  slug      TEXT        UNIQUE NOT NULL,
  label_en  TEXT        NOT NULL,
  label_hi  TEXT
);

CREATE TABLE user_interests (
  user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  interest_id SMALLINT    NOT NULL REFERENCES interests(id),
  PRIMARY KEY (user_id, interest_id)
);

-- ─────────────────────────────────────────────────────────────────────────────
-- Social graph
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE follows (
  follower_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  followee_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (follower_id, followee_id),
  CHECK (follower_id <> followee_id)
);
CREATE INDEX idx_follows_followee ON follows (followee_id);

CREATE TABLE friendships (
  user_a_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  user_b_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  status       TEXT        NOT NULL CHECK (status IN ('pending','accepted','blocked')),
  requested_by UUID        NOT NULL REFERENCES users(id),
  created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_a_id, user_b_id),
  CHECK (user_a_id < user_b_id)
);
CREATE TRIGGER trg_friendships_updated_at BEFORE UPDATE ON friendships
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE blocks (
  blocker_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  blocked_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reason     TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (blocker_id, blocked_id),
  CHECK (blocker_id <> blocked_id)
);

-- ─────────────────────────────────────────────────────────────────────────────
-- Voice rooms
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE rooms (
  id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id      UUID        NOT NULL REFERENCES users(id),
  title         TEXT        NOT NULL CHECK (length(title) BETWEEN 1 AND 60),
  topic         TEXT,
  cover_url     TEXT,
  language      TEXT        NOT NULL DEFAULT 'en',
  visibility    TEXT        NOT NULL CHECK (visibility IN ('public','private','followers_only')),
  password_hash TEXT,
  category      TEXT        NOT NULL,
  max_seats     SMALLINT    NOT NULL DEFAULT 8 CHECK (max_seats BETWEEN 2 AND 20),
  is_live       BOOLEAN     NOT NULL DEFAULT FALSE,
  agora_channel TEXT        UNIQUE,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  closed_at     TIMESTAMPTZ
);
CREATE INDEX idx_rooms_live_lang ON rooms (language, category) WHERE is_live;

CREATE TABLE room_members (
  room_id   UUID        NOT NULL REFERENCES rooms(id) ON DELETE CASCADE,
  user_id   UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  role      TEXT        NOT NULL CHECK (role IN ('host','co_host','speaker','audience')),
  joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (room_id, user_id)
);
CREATE INDEX idx_room_members_user ON room_members (user_id);

CREATE TABLE mic_seats (
  room_id   UUID        NOT NULL REFERENCES rooms(id) ON DELETE CASCADE,
  seat_no   SMALLINT    NOT NULL CHECK (seat_no BETWEEN 1 AND 20),
  user_id   UUID        REFERENCES users(id) ON DELETE SET NULL,
  is_muted  BOOLEAN     NOT NULL DEFAULT FALSE,
  is_locked BOOLEAN     NOT NULL DEFAULT FALSE,
  taken_at  TIMESTAMPTZ,
  PRIMARY KEY (room_id, seat_no)
);

CREATE TABLE room_bans (
  room_id    UUID        NOT NULL REFERENCES rooms(id) ON DELETE CASCADE,
  user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  banned_by  UUID        NOT NULL REFERENCES users(id),
  reason     TEXT,
  expires_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (room_id, user_id)
);

-- ─────────────────────────────────────────────────────────────────────────────
-- Chat (partitioned monthly)
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE messages (
  id           UUID        NOT NULL DEFAULT gen_random_uuid(),
  room_id      UUID,
  dm_thread_id UUID,
  sender_id    UUID        NOT NULL REFERENCES users(id),
  type         TEXT        NOT NULL CHECK (type IN ('text','emoji','gift','system','game')),
  body         TEXT,
  payload      JSONB,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (id, created_at),
  CHECK ( (room_id IS NULL) <> (dm_thread_id IS NULL) )
) PARTITION BY RANGE (created_at);

-- Bootstrap two partitions; pg_partman or a cron job rolls future ones.
CREATE TABLE messages_2026_05 PARTITION OF messages
  FOR VALUES FROM ('2026-05-01') TO ('2026-06-01');
CREATE TABLE messages_2026_06 PARTITION OF messages
  FOR VALUES FROM ('2026-06-01') TO ('2026-07-01');

CREATE INDEX idx_msg_room_time ON messages (room_id, created_at DESC) WHERE room_id IS NOT NULL;
CREATE INDEX idx_msg_dm_time   ON messages (dm_thread_id, created_at DESC) WHERE dm_thread_id IS NOT NULL;

CREATE TABLE dm_threads (
  id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  user_a_id    UUID        NOT NULL REFERENCES users(id),
  user_b_id    UUID        NOT NULL REFERENCES users(id),
  last_msg_at  TIMESTAMPTZ,
  UNIQUE (user_a_id, user_b_id),
  CHECK (user_a_id < user_b_id)
);

-- ─────────────────────────────────────────────────────────────────────────────
-- Games
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE games_catalog (
  code         TEXT        PRIMARY KEY,
  name_en      TEXT        NOT NULL,
  name_hi      TEXT,
  min_players  SMALLINT    NOT NULL,
  max_players  SMALLINT    NOT NULL,
  entry_coins  INT         NOT NULL DEFAULT 0,
  is_enabled   BOOLEAN     NOT NULL DEFAULT TRUE,
  rules_md     TEXT
);

CREATE TABLE games (
  id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  game_code   TEXT        NOT NULL REFERENCES games_catalog(code),
  room_id     UUID        REFERENCES rooms(id),
  state       TEXT        NOT NULL CHECK (state IN ('waiting','running','finished','aborted')),
  seed        TEXT        NOT NULL,
  started_at  TIMESTAMPTZ,
  ended_at    TIMESTAMPTZ,
  winner_id   UUID        REFERENCES users(id),
  payload     JSONB       NOT NULL DEFAULT '{}',
  created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_games_room ON games (room_id, created_at DESC);

CREATE TABLE game_players (
  game_id     UUID        NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  user_id     UUID        NOT NULL REFERENCES users(id),
  position    SMALLINT    NOT NULL,
  score       INT         NOT NULL DEFAULT 0,
  result      TEXT        CHECK (result IN ('win','lose','draw','left')),
  coins_delta INT         NOT NULL DEFAULT 0,
  xp_delta    INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (game_id, user_id)
);

CREATE TABLE game_events (
  id        BIGSERIAL,
  game_id   UUID        NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  seq       INT         NOT NULL,
  actor_id  UUID        REFERENCES users(id),
  type      TEXT        NOT NULL,
  payload   JSONB       NOT NULL,
  server_ts TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (id, server_ts),
  UNIQUE (game_id, seq)
) PARTITION BY RANGE (server_ts);

CREATE TABLE game_events_2026_05 PARTITION OF game_events
  FOR VALUES FROM ('2026-05-01') TO ('2026-06-01');
CREATE TABLE game_events_2026_06 PARTITION OF game_events
  FOR VALUES FROM ('2026-06-01') TO ('2026-07-01');

-- ─────────────────────────────────────────────────────────────────────────────
-- Economy
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE wallets (
  user_id                UUID        PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  coins_balance          BIGINT      NOT NULL DEFAULT 0 CHECK (coins_balance >= 0),
  diamonds_balance       BIGINT      NOT NULL DEFAULT 0 CHECK (diamonds_balance >= 0),
  total_recharged_paise  BIGINT      NOT NULL DEFAULT 0,
  total_withdrawn_paise  BIGINT      NOT NULL DEFAULT 0,
  updated_at             TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE coin_ledger (
  id                      BIGSERIAL,
  user_id                 UUID        NOT NULL REFERENCES users(id),
  delta_coins             BIGINT      NOT NULL,
  delta_diamonds          BIGINT      NOT NULL DEFAULT 0,
  reason                  TEXT        NOT NULL,
  ref_type                TEXT,
  ref_id                  UUID,
  balance_after_coins     BIGINT      NOT NULL,
  balance_after_diamonds  BIGINT      NOT NULL,
  created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE TABLE coin_ledger_2026_05 PARTITION OF coin_ledger
  FOR VALUES FROM ('2026-05-01') TO ('2026-06-01');
CREATE TABLE coin_ledger_2026_06 PARTITION OF coin_ledger
  FOR VALUES FROM ('2026-06-01') TO ('2026-07-01');

CREATE INDEX idx_coin_ledger_user_time ON coin_ledger (user_id, created_at DESC);

-- Global idempotency for wallet operations.
-- Non-partitioned so we can enforce a true unique key.
-- Old rows can be pruned after 30 days (longer than any retry window).
CREATE TABLE wallet_idem (
  key            TEXT        PRIMARY KEY,
  ledger_id      BIGINT      NOT NULL,
  ledger_created TIMESTAMPTZ NOT NULL,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_wallet_idem_created ON wallet_idem (created_at);

CREATE TABLE gifts_catalog (
  id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  code          TEXT        UNIQUE NOT NULL,
  name          TEXT        NOT NULL,
  cost_coins    INT         NOT NULL CHECK (cost_coins > 0),
  diamond_value INT         NOT NULL,
  lottie_url    TEXT        NOT NULL,
  thumb_url     TEXT        NOT NULL,
  rarity        TEXT        NOT NULL CHECK (rarity IN ('common','rare','epic','legendary')),
  is_enabled    BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE TABLE gift_transactions (
  id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  gift_id        UUID        NOT NULL REFERENCES gifts_catalog(id),
  sender_id      UUID        NOT NULL REFERENCES users(id),
  receiver_id    UUID        NOT NULL REFERENCES users(id),
  room_id        UUID        REFERENCES rooms(id),
  qty            INT         NOT NULL CHECK (qty > 0),
  total_coins    BIGINT      NOT NULL,
  total_diamonds BIGINT      NOT NULL,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_gifts_receiver_time ON gift_transactions (receiver_id, created_at DESC);

CREATE TABLE payments (
  id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id             UUID        NOT NULL REFERENCES users(id),
  provider            TEXT        NOT NULL DEFAULT 'razorpay',
  provider_order_id   TEXT        UNIQUE NOT NULL,
  provider_payment_id TEXT        UNIQUE,
  amount_paise        BIGINT      NOT NULL CHECK (amount_paise > 0),
  currency            CHAR(3)     NOT NULL DEFAULT 'INR',
  coins_credited      INT         NOT NULL,
  status              TEXT        NOT NULL CHECK (status IN ('created','authorized','captured','failed','refunded')),
  raw_webhook         JSONB,
  created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TRIGGER trg_payments_updated_at BEFORE UPDATE ON payments
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE payouts (
  id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         UUID        NOT NULL REFERENCES users(id),
  amount_paise    BIGINT      NOT NULL CHECK (amount_paise > 0),
  diamonds_burned BIGINT      NOT NULL CHECK (diamonds_burned > 0),
  upi_vpa         TEXT,
  status          TEXT        NOT NULL CHECK (status IN ('pending','processing','paid','rejected')),
  provider_ref    TEXT,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TRIGGER trg_payouts_updated_at BEFORE UPDATE ON payouts
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ─────────────────────────────────────────────────────────────────────────────
-- Atomic wallet movement: the only safe way to credit/debit coins.
-- ─────────────────────────────────────────────────────────────────────────────
CREATE OR REPLACE FUNCTION wallet_apply(
  p_user_id      UUID,
  p_delta_coins  BIGINT,
  p_delta_diam   BIGINT,
  p_reason       TEXT,
  p_ref_type     TEXT,
  p_ref_id       UUID,
  p_idem_key     TEXT
) RETURNS coin_ledger AS $$
DECLARE
  v_existing_id      BIGINT;
  v_existing_created TIMESTAMPTZ;
  v_row              coin_ledger;
  v_new_coins        BIGINT;
  v_new_diam         BIGINT;
BEGIN
  -- Idempotency: re-running with same idem_key returns the original row.
  IF p_idem_key IS NOT NULL THEN
    SELECT ledger_id, ledger_created
      INTO v_existing_id, v_existing_created
      FROM wallet_idem
     WHERE key = p_idem_key;
    IF FOUND THEN
      SELECT * INTO v_row FROM coin_ledger
        WHERE id = v_existing_id AND created_at = v_existing_created;
      RETURN v_row;
    END IF;
  END IF;

  UPDATE wallets
     SET coins_balance    = coins_balance    + p_delta_coins,
         diamonds_balance = diamonds_balance + p_delta_diam,
         updated_at       = NOW()
   WHERE user_id = p_user_id
   RETURNING coins_balance, diamonds_balance INTO v_new_coins, v_new_diam;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'wallet_not_found' USING ERRCODE = 'no_data_found';
  END IF;
  IF v_new_coins < 0 OR v_new_diam < 0 THEN
    RAISE EXCEPTION 'insufficient_balance' USING ERRCODE = 'check_violation';
  END IF;

  INSERT INTO coin_ledger (
    user_id, delta_coins, delta_diamonds, reason,
    ref_type, ref_id,
    balance_after_coins, balance_after_diamonds
  ) VALUES (
    p_user_id, p_delta_coins, p_delta_diam, p_reason,
    p_ref_type, p_ref_id,
    v_new_coins, v_new_diam
  )
  RETURNING * INTO v_row;

  IF p_idem_key IS NOT NULL THEN
    INSERT INTO wallet_idem (key, ledger_id, ledger_created)
    VALUES (p_idem_key, v_row.id, v_row.created_at);
  END IF;

  RETURN v_row;
END $$ LANGUAGE plpgsql;

-- ─────────────────────────────────────────────────────────────────────────────
-- XP & rewards
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE xp_levels (
  level   SMALLINT PRIMARY KEY,
  xp_min  INT      NOT NULL,
  perks   JSONB    NOT NULL DEFAULT '{}'
);

CREATE TABLE user_xp (
  user_id    UUID        PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  total_xp   INT         NOT NULL DEFAULT 0,
  level      SMALLINT    NOT NULL DEFAULT 1,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE daily_streaks (
  user_id         UUID        PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  current_streak  SMALLINT    NOT NULL DEFAULT 0,
  best_streak     SMALLINT    NOT NULL DEFAULT 0,
  last_claimed_on DATE,
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE daily_rewards_config (
  day_no        SMALLINT PRIMARY KEY,
  coins         INT      NOT NULL,
  bonus_payload JSONB
);

-- ─────────────────────────────────────────────────────────────────────────────
-- Moderation
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE reports (
  id                UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  reporter_id       UUID        NOT NULL REFERENCES users(id),
  target_user_id    UUID        REFERENCES users(id),
  target_room_id    UUID        REFERENCES rooms(id),
  target_message_id UUID,
  category          TEXT        NOT NULL,
  description       TEXT,
  evidence_url      TEXT,
  status            TEXT        NOT NULL DEFAULT 'open' CHECK (status IN ('open','reviewing','resolved','dismissed')),
  resolved_by       UUID        REFERENCES users(id),
  created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_reports_status ON reports (status, created_at DESC);

CREATE TABLE moderation_actions (
  id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
  target_user_id   UUID         NOT NULL REFERENCES users(id),
  action           TEXT         NOT NULL CHECK (action IN ('mute','kick','suspend','ban','warn')),
  scope            TEXT         NOT NULL CHECK (scope IN ('global','room')),
  scope_ref_id     UUID,
  duration_seconds INT,
  reason           TEXT         NOT NULL,
  performed_by     UUID         REFERENCES users(id),
  ai_confidence    NUMERIC(4,3),
  created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_mod_actions_target ON moderation_actions (target_user_id, created_at DESC);

CREATE TABLE otp_attempts (
  id          BIGSERIAL   PRIMARY KEY,
  phone_e164  TEXT        NOT NULL,
  ip          INET,
  success     BOOLEAN     NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_otp_phone_time ON otp_attempts (phone_e164, created_at DESC);

-- ─────────────────────────────────────────────────────────────────────────────
-- Notifications & admin
-- ─────────────────────────────────────────────────────────────────────────────
CREATE TABLE notifications (
  id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type       TEXT        NOT NULL,
  title      TEXT        NOT NULL,
  body       TEXT,
  payload    JSONB,
  read_at    TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_notif_user_unread ON notifications (user_id, created_at DESC) WHERE read_at IS NULL;

CREATE TABLE admins (
  user_id    UUID        PRIMARY KEY REFERENCES users(id),
  role       TEXT        NOT NULL CHECK (role IN ('superadmin','moderator','support','finance')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE feature_flags (
  key        TEXT        PRIMARY KEY,
  value      JSONB       NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TRIGGER trg_feature_flags_updated_at BEFORE UPDATE ON feature_flags
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();
