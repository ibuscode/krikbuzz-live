CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    role          VARCHAR(10)  NOT NULL DEFAULT 'FAN',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE matches (
    id         VARCHAR(50) PRIMARY KEY,
    team_a     VARCHAR(60) NOT NULL,
    team_b     VARCHAR(60) NOT NULL,
    status     VARCHAR(20) NOT NULL DEFAULT 'LIVE',
    last_seq   INT         NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE balls (
    id          BIGSERIAL PRIMARY KEY,
    match_id    VARCHAR(50) NOT NULL REFERENCES matches(id),
    seq         INT         NOT NULL,
    innings     INT         NOT NULL,
    over_no     INT         NOT NULL,
    ball_no     INT         NOT NULL,
    batter      VARCHAR(60) NOT NULL,
    bowler      VARCHAR(60) NOT NULL,
    runs_bat    INT         NOT NULL DEFAULT 0,
    extra_type  VARCHAR(10) NOT NULL DEFAULT 'NONE',
    extra_runs  INT         NOT NULL DEFAULT 0,
    is_legal    BOOLEAN     NOT NULL,
    is_wicket   BOOLEAN     NOT NULL DEFAULT FALSE,
    dismissal   VARCHAR(30),
    commentary  TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (match_id, seq)
);
CREATE INDEX idx_balls_over ON balls (match_id, innings, over_no);

CREATE TABLE predictions (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users(id),
    match_id   VARCHAR(50) NOT NULL REFERENCES matches(id),
    innings    INT         NOT NULL,
    over_no    INT         NOT NULL,
    bucket     VARCHAR(5)  NOT NULL,
    points     INT,
    scored     BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, match_id, innings, over_no)
);

CREATE TABLE chat_messages (
    id         BIGSERIAL PRIMARY KEY,
    match_id   VARCHAR(50)  NOT NULL REFERENCES matches(id),
    user_id    BIGINT       NOT NULL REFERENCES users(id),
    text       VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_match ON chat_messages (match_id, id);

INSERT INTO matches (id, team_a, team_b) VALUES ('demo', 'Chennai Kings', 'Mumbai Strikers');
