-- Одна база orders_demo, две схемы: витрина магазина и склад.
-- Состав колонок минимальный: здесь только то, что участвует в проверках.

CREATE SCHEMA IF NOT EXISTS shop      AUTHORIZATION orders;
CREATE SCHEMA IF NOT EXISTS warehouse AUTHORIZATION orders;

-- ============================================================
-- shop: заказы и справочник покупателей
-- ============================================================

-- Справочник, из которого заглушка берёт данные для обогащения заказа.
CREATE TABLE IF NOT EXISTS shop.customer (
    customer_id  varchar(20)  PRIMARY KEY,
    name         varchar(100) NOT NULL,
    email        varchar(100) NOT NULL,
    city         varchar(100) NOT NULL
);

-- Заказ, заведённый заглушкой по сообщению из Kafka.
CREATE TABLE IF NOT EXISTS shop.orders (
    order_id     bigserial     PRIMARY KEY,
    number       varchar(40)   NOT NULL,
    customer_id  varchar(20)   NOT NULL,
    amount       numeric(12,2) NOT NULL,
    status       varchar(20)   NOT NULL,
    payment_id   varchar(40),
    created_at   timestamptz   NOT NULL
);
CREATE INDEX IF NOT EXISTS orders_number_idx ON shop.orders (number);

CREATE TABLE IF NOT EXISTS shop.order_line (
    line_id   bigserial     PRIMARY KEY,
    number    varchar(40)   NOT NULL,
    sku       varchar(20)   NOT NULL,
    title     varchar(100)  NOT NULL,
    quantity  integer       NOT NULL,
    price     numeric(12,2) NOT NULL
);
CREATE INDEX IF NOT EXISTS order_line_number_idx ON shop.order_line (number);

-- ============================================================
-- warehouse: отгрузки, собранные из накладных по SFTP
-- ============================================================

CREATE SEQUENCE IF NOT EXISTS warehouse.shipment_id_seq      START 100000;
CREATE SEQUENCE IF NOT EXISTS warehouse.shipment_line_id_seq START 100000;

CREATE TABLE IF NOT EXISTS warehouse.shipment (
    shipment_id  bigint       PRIMARY KEY,
    number       varchar(40)  NOT NULL,
    order_number varchar(40)  NOT NULL,
    carrier      varchar(40)  NOT NULL,
    shipped_on   date         NOT NULL,
    status       varchar(20)  NOT NULL,
    loaded_at    timestamptz  NOT NULL
);
CREATE INDEX IF NOT EXISTS shipment_order_idx ON warehouse.shipment (order_number);

CREATE TABLE IF NOT EXISTS warehouse.shipment_line (
    line_id     bigint      PRIMARY KEY,
    shipment_id bigint      NOT NULL,
    sku         varchar(20) NOT NULL,
    quantity    integer     NOT NULL
);
CREATE INDEX IF NOT EXISTS shipment_line_shipment_idx ON warehouse.shipment_line (shipment_id);
