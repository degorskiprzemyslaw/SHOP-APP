CREATE TABLE products
(
    id         UUID PRIMARY KEY,
    name       VARCHAR(200)             NOT NULL,
    stock      INTEGER                  NOT NULL CHECK (stock >= 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version    BIGINT                   NOT NULL DEFAULT 0
);

CREATE TABLE reservations
(
    id         UUID PRIMARY KEY,
    order_id   UUID                     NOT NULL UNIQUE,
    status     VARCHAR(20)              NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version    BIGINT                   NOT NULL DEFAULT 0
);

CREATE TABLE reservation_items
(
    id             UUID PRIMARY KEY,
    reservation_id UUID    NOT NULL REFERENCES reservations (id) ON DELETE CASCADE,
    product_id     UUID    NOT NULL REFERENCES products (id),
    quantity       INTEGER NOT NULL CHECK (quantity > 0)
);

CREATE INDEX idx_reservation_items_reservation_id ON reservation_items (reservation_id);
