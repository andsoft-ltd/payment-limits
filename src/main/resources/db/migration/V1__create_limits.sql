CREATE TABLE account_limit
(
    account_id  UUID           PRIMARY KEY,
    daily_limit NUMERIC(19, 2) NOT NULL,
    CONSTRAINT ck_account_limit_positive CHECK (daily_limit > 0)
);

CREATE TABLE reservation
(
    id                UUID                     PRIMARY KEY,
    account_id        UUID                     NOT NULL,
    payment_reference VARCHAR(64)              NOT NULL,
    amount            NUMERIC(19, 2)           NOT NULL,
    status            VARCHAR(20)              NOT NULL,
    reservation_date  DATE                     NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    released_at       TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_reservation_account FOREIGN KEY (account_id) REFERENCES account_limit (account_id),
    CONSTRAINT uk_reservation_payment_reference UNIQUE (payment_reference),
    CONSTRAINT ck_reservation_amount_positive CHECK (amount > 0)
);

CREATE INDEX ix_reservation_account_date ON reservation (account_id, reservation_date);
