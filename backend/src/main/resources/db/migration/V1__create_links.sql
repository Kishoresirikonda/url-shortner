CREATE SEQUENCE links_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE links (
    id           BIGINT        PRIMARY KEY DEFAULT nextval('links_id_seq'),
    code         VARCHAR(32)   NOT NULL,
    original_url VARCHAR(2048) NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    expires_at   TIMESTAMPTZ   NULL,
    click_count  BIGINT        NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uq_links_code ON links (code);
