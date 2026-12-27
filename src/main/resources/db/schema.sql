CREATE TABLE IF NOT EXISTS users (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    payee_address text        NOT NULL UNIQUE CHECK (payee_address ~ '^@[a-z0-9._]{3,30}$'),
    first_name    text        NOT NULL CHECK (first_name <> ''),
    last_name     text        NOT NULL CHECK (last_name <> ''),
    password_hash text        NOT NULL,
    role          text        NOT NULL CHECK (role IN ('CUSTOMER', 'ADMINISTRATOR')),
    created_at    timestamptz NOT NULL DEFAULT now()
);

-- The id is the account number customers see.
CREATE TABLE IF NOT EXISTS accounts (
    id         bigint GENERATED ALWAYS AS IDENTITY (START WITH 4000100001) PRIMARY KEY,
    owner_id   bigint         NOT NULL REFERENCES users,
    type       text           NOT NULL CHECK (type IN ('PERSONAL', 'BUSINESS', 'SAVINGS')),
    balance    numeric(14, 2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
    created_at timestamptz    NOT NULL DEFAULT now(),
    UNIQUE (owner_id, type)
);

-- from_account is null for a cash deposit made by an administrator.
CREATE TABLE IF NOT EXISTS transactions (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_account bigint REFERENCES accounts,
    to_account   bigint         NOT NULL REFERENCES accounts,
    amount       numeric(14, 2) NOT NULL CHECK (amount > 0),
    note         text           NOT NULL DEFAULT '',
    created_at   timestamptz    NOT NULL DEFAULT now(),
    CHECK (from_account IS DISTINCT FROM to_account)
);

CREATE INDEX IF NOT EXISTS transactions_from ON transactions (from_account, created_at DESC);
CREATE INDEX IF NOT EXISTS transactions_to ON transactions (to_account, created_at DESC);

-- Later additions, written so that an existing database picks them up on the next launch.
ALTER TABLE users ADD COLUMN IF NOT EXISTS failed_sign_ins int NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS locked_until timestamptz;
ALTER TABLE accounts ADD COLUMN IF NOT EXISTS frozen boolean NOT NULL DEFAULT false;
-- to_account is null when cash is paid out.
ALTER TABLE transactions ALTER COLUMN to_account DROP NOT NULL;

-- Money in a goal has left the account, so it cannot be spent by accident.
CREATE TABLE IF NOT EXISTS goals (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id   bigint         NOT NULL REFERENCES users,
    name       text           NOT NULL CHECK (name <> ''),
    target     numeric(14, 2) NOT NULL CHECK (target > 0),
    saved      numeric(14, 2) NOT NULL DEFAULT 0 CHECK (saved >= 0),
    closed     boolean        NOT NULL DEFAULT false,
    created_at timestamptz    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS goals_owner ON goals (owner_id);
ALTER TABLE transactions ADD COLUMN IF NOT EXISTS goal_id bigint REFERENCES goals;

CREATE TABLE IF NOT EXISTS money_requests (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    requester_id bigint         NOT NULL REFERENCES users,
    payer_id     bigint         NOT NULL REFERENCES users,
    amount       numeric(14, 2) NOT NULL CHECK (amount > 0),
    note         text           NOT NULL DEFAULT '',
    status       text           NOT NULL DEFAULT 'WAITING' CHECK (status IN ('WAITING', 'PAID', 'DECLINED', 'WITHDRAWN')),
    created_at   timestamptz    NOT NULL DEFAULT now(),
    CHECK (requester_id <> payer_id)
);
CREATE INDEX IF NOT EXISTS money_requests_requester ON money_requests (requester_id, created_at DESC);
CREATE INDEX IF NOT EXISTS money_requests_payer ON money_requests (payer_id, created_at DESC);

-- next_on is always first_on plus a whole number of weeks or months, so the 31st comes back after February.
CREATE TABLE IF NOT EXISTS standing_orders (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_account bigint         NOT NULL REFERENCES accounts,
    payee_id     bigint         NOT NULL REFERENCES users,
    amount       numeric(14, 2) NOT NULL CHECK (amount > 0),
    note         text           NOT NULL DEFAULT '',
    every        text           NOT NULL CHECK (every IN ('WEEK', 'MONTH')),
    first_on     date           NOT NULL,
    next_on      date           NOT NULL,
    runs         int            NOT NULL DEFAULT 0,
    last_problem text,
    cancelled    boolean        NOT NULL DEFAULT false
);
CREATE INDEX IF NOT EXISTS standing_orders_due ON standing_orders (next_on) WHERE NOT cancelled;

ALTER TABLE transactions ADD COLUMN IF NOT EXISTS category text NOT NULL DEFAULT 'OTHER';
