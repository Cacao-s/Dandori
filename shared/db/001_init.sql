-- Dandori schema version 1
-- 唯一來源：Android（SQLDelight）與 Phase 2 iOS（GRDB）共用。
-- 版本號由各平台的 migration 執行器寫入 PRAGMA user_version，不寫在這個檔案裡。
-- 時間是 epoch 毫秒；日期是 'YYYY-MM-DD'；時刻是 'HH:MM'；布林是 0／1。

CREATE TABLE shop (
  id                TEXT NOT NULL PRIMARY KEY CHECK (id = 'shop'),
  shop_name         TEXT NOT NULL CHECK (length(shop_name) > 0),
  redeem_threshold  INTEGER NOT NULL DEFAULT 10 CHECK (redeem_threshold >= 1),
  last_backup_at    INTEGER,
  created_at        INTEGER NOT NULL,
  updated_at        INTEGER NOT NULL
);

CREATE TABLE quick_note (
  id          TEXT NOT NULL PRIMARY KEY,
  text        TEXT NOT NULL CHECK (length(text) > 0),
  sort_order  INTEGER NOT NULL
);

CREATE TABLE staff (
  id          TEXT NOT NULL PRIMARY KEY,
  code        TEXT NOT NULL UNIQUE,
  name        TEXT NOT NULL CHECK (length(name) > 0),
  role        TEXT NOT NULL CHECK (role IN ('owner', 'staff')),
  pin_hash    TEXT NOT NULL,
  active      INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL
);

CREATE TABLE category (
  id          TEXT NOT NULL PRIMARY KEY,
  name        TEXT NOT NULL CHECK (length(name) > 0),
  sort_order  INTEGER NOT NULL DEFAULT 0,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL,
  deleted_at  INTEGER
);

CREATE TABLE item (
  id            TEXT NOT NULL PRIMARY KEY,
  category_id   TEXT NOT NULL REFERENCES category(id),
  name          TEXT NOT NULL CHECK (length(name) > 0),
  price         INTEGER NOT NULL CHECK (price >= 0),
  earns_points  INTEGER NOT NULL DEFAULT 1 CHECK (earns_points IN (0, 1)),
  track_stock   INTEGER NOT NULL DEFAULT 0 CHECK (track_stock IN (0, 1)),
  sold_out      INTEGER NOT NULL DEFAULT 0 CHECK (sold_out IN (0, 1)),
  sort_order    INTEGER NOT NULL DEFAULT 0,
  created_at    INTEGER NOT NULL,
  updated_at    INTEGER NOT NULL,
  deleted_at    INTEGER
);
CREATE INDEX item_category ON item(category_id);

-- 品項圖片：App 縮成長邊 448 像素以內的 WebP，存在資料庫裡，跟著備份檔走；不經過網路
CREATE TABLE item_image (
  item_id     TEXT NOT NULL PRIMARY KEY REFERENCES item(id),
  image       BLOB NOT NULL,
  updated_at  INTEGER NOT NULL
);

CREATE TABLE member (
  id          TEXT NOT NULL PRIMARY KEY,
  phone       TEXT NOT NULL,
  name        TEXT,
  note        TEXT,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL,
  deleted_at  INTEGER
);
CREATE UNIQUE INDEX member_phone ON member(phone) WHERE deleted_at IS NULL;

CREATE TABLE promotion (
  id           TEXT NOT NULL PRIMARY KEY,
  name         TEXT NOT NULL CHECK (length(name) > 0),
  kind         TEXT NOT NULL CHECK (kind IN ('second', 'timed')),
  scope        TEXT NOT NULL CHECK (scope IN ('all', 'category', 'item')),
  pay_percent  INTEGER NOT NULL CHECK (pay_percent BETWEEN 0 AND 100),
  days_mask    INTEGER NOT NULL DEFAULT 0 CHECK (days_mask BETWEEN 0 AND 127),
  start_time   TEXT,
  end_time     TEXT,
  start_date   TEXT,
  end_date     TEXT,
  active       INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
  created_at   INTEGER NOT NULL,
  updated_at   INTEGER NOT NULL,
  deleted_at   INTEGER
);

CREATE TABLE promotion_target (
  promotion_id  TEXT NOT NULL REFERENCES promotion(id),
  target_id     TEXT NOT NULL,
  PRIMARY KEY (promotion_id, target_id)
);

CREATE TABLE orders (
  id              TEXT NOT NULL PRIMARY KEY,
  business_date   TEXT NOT NULL,
  serial          INTEGER NOT NULL CHECK (serial >= 1),
  created_at      INTEGER NOT NULL,
  staff_id        TEXT NOT NULL REFERENCES staff(id),
  member_id       TEXT REFERENCES member(id),
  type            TEXT NOT NULL CHECK (type IN ('dine_in', 'takeout', 'delivery')),
  table_no        TEXT,
  note            TEXT,
  subtotal        INTEGER NOT NULL CHECK (subtotal >= 0),
  discount        INTEGER NOT NULL CHECK (discount >= 0),
  total           INTEGER NOT NULL CHECK (total >= 0),
  promotion_id    TEXT,
  promotion_name  TEXT,
  payment         TEXT NOT NULL CHECK (payment IN ('cash', 'mobile')),
  cash_received   INTEGER,
  status          TEXT NOT NULL CHECK (status IN ('making', 'ready', 'done', 'void')),
  status_at       INTEGER NOT NULL,
  voided_at       INTEGER,
  voided_by       TEXT REFERENCES staff(id),
  UNIQUE (business_date, serial),
  CHECK (total = subtotal - discount),
  CHECK (payment = 'cash' OR cash_received IS NULL)
);
CREATE INDEX orders_member ON orders(member_id);

CREATE TABLE order_line (
  id            TEXT NOT NULL PRIMARY KEY,
  order_id      TEXT NOT NULL REFERENCES orders(id),
  line_no       INTEGER NOT NULL,
  item_id       TEXT NOT NULL,
  category_id   TEXT NOT NULL,
  name          TEXT NOT NULL,
  price         INTEGER NOT NULL CHECK (price >= 0),
  qty           INTEGER NOT NULL CHECK (qty > 0),
  note          TEXT,
  redeemed      INTEGER NOT NULL DEFAULT 0 CHECK (redeemed IN (0, 1)),
  earns_points  INTEGER NOT NULL CHECK (earns_points IN (0, 1)),
  CHECK (redeemed = 0 OR qty = 1)
);
CREATE INDEX order_line_order ON order_line(order_id);

CREATE TABLE stock_move (
  id          TEXT NOT NULL PRIMARY KEY,
  item_id     TEXT NOT NULL REFERENCES item(id),
  qty         INTEGER NOT NULL CHECK (qty <> 0),
  reason      TEXT NOT NULL CHECK (reason IN ('restock', 'sale', 'void', 'count')),
  order_id    TEXT REFERENCES orders(id),
  staff_id    TEXT NOT NULL REFERENCES staff(id),
  note        TEXT,
  created_at  INTEGER NOT NULL
);
CREATE INDEX stock_move_item ON stock_move(item_id);
CREATE INDEX stock_move_order ON stock_move(order_id);

CREATE TABLE point_move (
  id          TEXT NOT NULL PRIMARY KEY,
  member_id   TEXT NOT NULL REFERENCES member(id),
  points      INTEGER NOT NULL CHECK (points <> 0),
  reason      TEXT NOT NULL CHECK (reason IN ('earn', 'redeem', 'void')),
  order_id    TEXT NOT NULL REFERENCES orders(id),
  staff_id    TEXT NOT NULL REFERENCES staff(id),
  created_at  INTEGER NOT NULL
);
CREATE INDEX point_move_member ON point_move(member_id);
CREATE INDEX point_move_order ON point_move(order_id);

CREATE TABLE clock_record (
  id        TEXT NOT NULL PRIMARY KEY,
  staff_id  TEXT NOT NULL REFERENCES staff(id),
  in_at     INTEGER NOT NULL,
  out_at    INTEGER,
  CHECK (out_at IS NULL OR out_at >= in_at)
);
CREATE INDEX clock_record_staff ON clock_record(staff_id, in_at);

CREATE TABLE shift (
  id          TEXT NOT NULL PRIMARY KEY,
  staff_id    TEXT NOT NULL REFERENCES staff(id),
  date        TEXT NOT NULL,
  start_time  TEXT NOT NULL,
  end_time    TEXT NOT NULL,
  note        TEXT,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL,
  deleted_at  INTEGER,
  CHECK (start_time < end_time)
);
CREATE INDEX shift_date ON shift(date);
