# Демо-стенд автотестов: интернет-заказы

[![tests](https://github.com/PaulSPuntusov/orders-demo/actions/workflows/tests.yml/badge.svg)](https://github.com/PaulSPuntusov/orders-demo/actions/workflows/tests.yml)

Учебный проект: автотесты сервиса обработки заказов, полностью работающие на локальной машине.
Все внешние системы заменены заглушками, поэтому стенд поднимается одной командой и не требует
доступа к чужой инфраструктуре.

## Что внутри

```
Kafka (SSL)  ──►  слушатель заказов  ──►  заказ по REST  ──►  проверки
                          │
                          └──►  запись в Postgres (shop.orders, shop.order_line)

SFTP-сервер  ──►  ShipmentIn  ──►  заглушка склада  ──►  Postgres (warehouse.*)
```

| Компонент | Роль |
|---|---|
| `orders.stub.OrderListener` | слушает три топика, разбирает события заказов |
| `orders.stub.OrderStore` | держит заказы в памяти и обогащает их данными покупателя |
| `orders.stub.OrderWriter` | заводит заказ и его позиции в базе |
| `orders.stub.StubController` | отдаёт заказы по REST на `localhost:8081` |
| `orders.stub.SftpServer` | локальный SFTP на Apache MINA SSHD, порт 2223 |
| `orders.stub.ShipmentStub` | разбирает накладную из `ShipmentIn` и заводит отгрузку |

Тесты на TestNG, отчётность — Allure, доступ к БД — Hibernate, проверки — AssertJ.

## Сценарии проверок

| Набор | Что проверяется |
|---|---|
| `OrderCreationTest` | заказ доходит до REST, обогащается покупателем из справочника, попадает в базу |
| `OrderReviewTest` | решение по сумме: до порога — `PAID`, выше — `REVIEW`, граница включительно |
| `OrderPaymentTest` | склейка двух событий: заказ и пришедшая позже оплата |
| `BulkOrdersTest` | пакет заказов одним сообщением, фильтр по статусу |
| `ShipmentTest` | накладная по SFTP превращается в отгрузку с позициями |

## Требования

- JDK 21 или новее (Maven ставить не нужно — в проекте есть wrapper)
- Docker Desktop

## Запуск

Сертификаты для Kafka с SSL создаются один раз:

```
powershell -ExecutionPolicy Bypass -File docker/kafka/generate-certs.ps1
```

Поднять Postgres и Kafka:

```
docker compose -f docker/docker-compose.yml up -d
```

Скопировать `.env.example` в `.env` — настройки стенда берутся оттуда, задавать переменные
окружения вручную не нужно:

```
cp .env.example .env
```

Прогнать тесты:

```
./mvnw test
```

Если какая-то переменная задана в окружении, она перебивает значение из файла: так стенд
запускается в CI, где настройки приходят из секретов, а `.env` в репозитории нет.

Ожидаемый результат: `Tests run: 17, Failures: 0, Errors: 0`.

Погасить стенд:

```
docker compose -f docker/docker-compose.yml down -v
```

Флаг `-v` удаляет тома, поэтому при следующем старте база создастся заново из
`docker/postgres/init` — там же лежит вся схема.

## Порты

| Порт | Что |
|---|---|
| 5433 | Postgres |
| 9192 / 9193 | Kafka: PLAINTEXT для отладки и SSL для стенда |
| 8081 | REST-заглушка |
| 2223 | SFTP-сервер (поднимается тестами, не контейнер) |

Порты смещены относительно значений по умолчанию, чтобы стенд не конфликтовал с уже
установленными на машине Postgres и Kafka.

## Формат событий

Одна структура на три типа событий, тип задаётся полем `eventType`:

```json
{
  "eventId": "9f1c...",
  "eventType": "ORDER_CREATED",
  "order": {
    "number": "ORD-1000001",
    "customerId": "C-0001",
    "amount": 3100.00,
    "lines": [{"sku": "SKU-01", "title": "Кружка керамическая", "quantity": 2, "price": 450.00}]
  }
}
```

`ORDER_PAID` несёт блок `payment`, `ORDERS_BULK` — массив `orders`.

## Структура

```
src/main/java/orders/
    config/   разбор application.yml, значения ${ENV} из переменных окружения
    db/       единственный класс доступа к базе
    message/  формат событий и формат ответа REST
    model/    пять сущностей: покупатель, заказ, позиция, отгрузка, позиция отгрузки
    stub/     заглушки внешних систем
src/test/java/orders/
    support/  отправка в Kafka, клиент REST, загрузка по SFTP, сборка тестовых данных
docker/       compose, схема БД, генерация сертификатов
```

## Данные

Все идентификаторы, наименования, адреса и суммы в проекте выдуманы и не относятся
к каким-либо реальным лицам или организациям.
