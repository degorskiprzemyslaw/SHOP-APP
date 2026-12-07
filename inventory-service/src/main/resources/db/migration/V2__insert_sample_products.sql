-- Sample data for local development. The ids are the ones used in order-service/requests/orders.http,
-- so an order created from that file can be reserved right away.
-- A real system would not seed products in a migration.
INSERT INTO products (id, name, stock, created_at, updated_at)
VALUES ('3fa85f64-5717-4562-b3fc-2c963f66afa6', 'Mechanical keyboard', 100, now(), now()),
       ('7c9e6679-7425-40de-944b-e07fc1f90ae7', 'USB-C cable', 5, now(), now());
