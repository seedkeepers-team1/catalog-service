CREATE TABLE lot (
    id      BIGSERIAL PRIMARY KEY,
    variety VARCHAR(255) NOT NULL CHECK (length(trim(variety)) > 0),
    packets INTEGER      NOT NULL CHECK (packets >= 0),
    version INTEGER      NOT NULL DEFAULT 0
);

CREATE TABLE reservation (
    id           BIGSERIAL PRIMARY KEY,
    lot_id       BIGINT        NOT NULL REFERENCES lot (id),
    member_id    VARCHAR(255)  NOT NULL,
    packets      INTEGER       NOT NULL CHECK (packets > 0),
    growing_plan VARCHAR(1000) NOT NULL CHECK (length(trim(growing_plan)) > 0),
    reserved_at  TIMESTAMPTZ   NOT NULL
);