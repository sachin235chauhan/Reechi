-- Seed data for Reechi. Run AFTER 0001_init/migration.sql.
-- Idempotent via ON CONFLICT.

-- Interests
INSERT INTO interests (slug, label_en, label_hi) VALUES
  ('music',   'Music',        'संगीत'),
  ('gaming',  'Gaming',       'गेमिंग'),
  ('movies',  'Movies',       'फिल्में'),
  ('cricket', 'Cricket',      'क्रिकेट'),
  ('study',   'Study',        'पढ़ाई'),
  ('dating',  'Dating',       'डेटिंग'),
  ('comedy',  'Comedy',       'कॉमेडी'),
  ('news',    'News',         'समाचार'),
  ('travel',  'Travel',       'यात्रा'),
  ('tech',    'Technology',   'टेक्नोलॉजी')
ON CONFLICT (slug) DO NOTHING;

-- Game catalog
INSERT INTO games_catalog (code, name_en, name_hi, min_players, max_players, entry_coins) VALUES
  ('ludo',       'Ludo',         'लूडो',         2, 4,  10),
  ('uno',        'UNO',          'यूनो',          2, 4,  10),
  ('quiz',       'Quiz Battle',  'क्विज़ बैटल',    2, 8,   0),
  ('truth_dare', 'Truth or Dare','सच या दम',     2, 8,   0)
ON CONFLICT (code) DO NOTHING;

-- XP curve: roughly exponential. level 1=0, 2=100, 3=300, 4=700, 5=1500 ...
INSERT INTO xp_levels (level, xp_min, perks) VALUES
  (1,    0, '{"badge":"newbie"}'),
  (2,  100, '{}'),
  (3,  300, '{}'),
  (4,  700, '{}'),
  (5, 1500, '{"badge":"regular"}'),
  (6, 3100, '{}'),
  (7, 6300, '{}'),
  (8,12700, '{}'),
  (9,25500, '{}'),
  (10,51100,'{"badge":"veteran","aura":"silver"}')
ON CONFLICT (level) DO NOTHING;

-- 7-day daily reward cycle (loops)
INSERT INTO daily_rewards_config (day_no, coins, bonus_payload) VALUES
  (1,  20, NULL),
  (2,  30, NULL),
  (3,  50, NULL),
  (4,  70, NULL),
  (5, 100, NULL),
  (6, 150, NULL),
  (7, 300, '{"gift_code":"daily_chest","qty":1}')
ON CONFLICT (day_no) DO NOTHING;

-- A starter set of gifts. lottie/thumb URLs to be replaced with real CDN paths.
INSERT INTO gifts_catalog (code, name, cost_coins, diamond_value, lottie_url, thumb_url, rarity) VALUES
  ('rose',      'Rose',          10,   5,  'https://cdn.reechi.app/gifts/rose.json',     'https://cdn.reechi.app/gifts/rose.png',     'common'),
  ('chai',      'Cup of Chai',   25,  12,  'https://cdn.reechi.app/gifts/chai.json',     'https://cdn.reechi.app/gifts/chai.png',     'common'),
  ('crown',     'Crown',        500, 250,  'https://cdn.reechi.app/gifts/crown.json',    'https://cdn.reechi.app/gifts/crown.png',    'rare'),
  ('rocket',    'Rocket',      2000,1000,  'https://cdn.reechi.app/gifts/rocket.json',   'https://cdn.reechi.app/gifts/rocket.png',   'epic'),
  ('taj_mahal', 'Taj Mahal',  10000,5500,  'https://cdn.reechi.app/gifts/tajmahal.json', 'https://cdn.reechi.app/gifts/tajmahal.png', 'legendary')
ON CONFLICT (code) DO NOTHING;

-- Default feature flags
INSERT INTO feature_flags (key, value) VALUES
  ('low_data_mode_default', 'false'::jsonb),
  ('max_room_capacity',     '100'::jsonb),
  ('voice_codec_default',   '"opus_24k"'::jsonb),
  ('enable_payouts',        'false'::jsonb),
  ('min_payout_paise',      '50000'::jsonb)
ON CONFLICT (key) DO NOTHING;
