CREATE TABLE users (
    id            uuid PRIMARY KEY,
    email         text        NOT NULL UNIQUE CHECK (email = lower(email)),
    password_hash text        NOT NULL,
    timezone      text        NOT NULL,
    week_start    text        NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE habits (
    id                 uuid PRIMARY KEY,
    user_id            uuid           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name               text           NOT NULL,
    icon               text           NOT NULL,
    color              text           NOT NULL,
    category           text           NOT NULL DEFAULT '',
    kind               text           NOT NULL,
    sort_order         int            NOT NULL,
    schedule_type      text           NOT NULL,
    schedule_params    jsonb          NOT NULL DEFAULT '{}',
    goal_target        numeric(12, 3) NOT NULL,
    goal_unit          text           NOT NULL DEFAULT '',
    goal_increment     numeric(12, 3) NOT NULL,
    goal_mode          text           NOT NULL,
    checklist_required int,
    created_on         date           NOT NULL,
    archived_at        timestamptz,
    version            bigint         NOT NULL DEFAULT 0,
    created_at         timestamptz    NOT NULL DEFAULT now()
);
CREATE INDEX idx_habits_user_order ON habits (user_id, sort_order);

CREATE TABLE habit_substeps (
    habit_id uuid NOT NULL REFERENCES habits (id) ON DELETE CASCADE,
    id       text NOT NULL,
    title    text NOT NULL,
    position int  NOT NULL,
    PRIMARY KEY (habit_id, id)
);

CREATE TABLE habit_goal_history (
    habit_id        uuid           NOT NULL REFERENCES habits (id) ON DELETE CASCADE,
    valid_from      date           NOT NULL,
    target          numeric(12, 3) NOT NULL,
    previous_target numeric(12, 3) NOT NULL,
    PRIMARY KEY (habit_id, valid_from)
);

CREATE TABLE entries (
    habit_id  uuid           NOT NULL REFERENCES habits (id) ON DELETE CASCADE,
    day       date           NOT NULL,
    value     numeric(12, 3) NOT NULL,
    steps     text[]         NOT NULL DEFAULT '{}',
    logged_at timestamptz    NOT NULL DEFAULT now(),
    PRIMARY KEY (habit_id, day)
);

CREATE TABLE idempotency_keys (
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    key        text        NOT NULL,
    response   jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, key)
);
CREATE INDEX idx_idempotency_created ON idempotency_keys (created_at);
