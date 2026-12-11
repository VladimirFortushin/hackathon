
# Friends & Referral Service

Backend-сервис друзей и реферальных приглашений,
разработанный в рамках хакатона.

Сервис предоставляет REST API для регистрации пользователей,
реферальных приглашений, управления заявками в друзья
и дружескими связями.

## Возможности

- Регистрация с уникальным логином.
- Генерация персональных реферальных кодов.
- Регистрация по реферальному приглашению.
- Получение списка приглашённых пользователей.
- Отправка заявок в друзья.
- Получение входящих и исходящих заявок.
- Принятие, отклонение и отмена заявок.
- Получение списка друзей.
- Удаление дружеских связей.
- Идемпотентность повторных операций.
- Защита от конкурентных запросов.
- Сохранение истории заявок.

## Технологический стек

| Технология | Назначение |
|---|---|
| Java 21 | Язык программирования |
| JDK HttpServer | HTTP-сервер |
| PostgreSQL 17 | Реляционная база данных |
| JDBC | Доступ к базе данных |
| HikariCP | Пул соединений |
| Flyway | Миграции базы данных |
| Jackson | JSON-сериализация |
| SLF4J / Logback | Логирование |
| Maven | Сборка проекта |
| JUnit 5 | Автоматизированные тесты |
| Testcontainers | Интеграционное тестирование |
| Docker Compose | Развёртывание |
| OpenAPI 3.0 | Документация REST API |

Spring Framework, Spring Boot и другие серверные
фреймворки не используются.

## Быстрый запуск

### Требования

- Docker.
- Docker Compose v2.

### Запуск приложения

В корне проекта выполнить:

```bash
docker compose up -d --build
```

Проверить состояние контейнеров:

```bash
docker compose ps
```

Приложение будет доступно по адресу:

http://localhost:8080

Проверка работоспособности:

```bash
curl http://localhost:8080/health
```

Ожидаемый ответ:

```json
{
  "status": "UP"
}
```

Миграции базы данных и создание демонстрационных
пользователей выполняются автоматически при запуске.

### Остановка

```bash
docker compose down
```

Данные PostgreSQL сохраняются между перезапусками.

Для полного сброса базы данных:

```bash
docker compose down -v
```

Внимание: данная команда удаляет все сохранённые данные.

## Локальный запуск без контейнера приложения

Дополнительно потребуются Java 21 и Maven.

Запустить PostgreSQL:

```bash
docker compose up -d postgres
```

Собрать приложение:

```bash
mvn clean package -DskipTests
```

Запустить приложение:

```bash
java -jar target/friends-referral-service-1.0.0-SNAPSHOT.jar
```

## Демонстрационные пользователи

| ID | Login | Referral code |
|---|---|---|
| 1 | U1 | DEMO0001 |
| 2 | U2 | DEMO0002 |
| 3 | U3 | DEMO0003 |
| 4 | U4 | DEMO0004 |
| 5 | U5 | DEMO0005 |

Пользователи создаются при инициализации новой базы данных.

## Идентификация пользователя

Для защищённых эндпоинтов используется HTTP-заголовок:

```http
X-User-Id: 1
```

Это упрощённый механизм идентификации для демонстрации
бизнес-логики, а не полноценная аутентификация.

## REST API

| Метод | Эндпоинт | Описание |
|---|---|---|
| GET | /health | Проверка работоспособности |
| POST | /api/v1/users | Регистрация |
| GET | /api/v1/me | Текущий пользователь |
| GET | /api/v1/me/referral-code | Реферальный код |
| GET | /api/v1/me/referrals | Приглашённые пользователи |
| POST | /api/v1/friend-requests | Отправка заявки |
| GET | /api/v1/friend-requests/incoming | Входящие заявки |
| GET | /api/v1/friend-requests/outgoing | Исходящие заявки |
| POST | /api/v1/friend-requests/{id}/accept | Принятие |
| POST | /api/v1/friend-requests/{id}/reject | Отклонение |
| POST | /api/v1/friend-requests/{id}/cancel | Отмена |
| GET | /api/v1/me/friends | Список друзей |
| DELETE | /api/v1/me/friends/{id} | Удаление друга |

Полная спецификация: [OpenAPI](docs/openapi.yaml).

## Примеры использования

### Регистрация по реферальному коду

```http
POST /api/v1/users
Content-Type: application/json

{
  "login": "new-user",
  "referralCode": "DEMO0001"
}
```

Пример ответа HTTP 200:

```json
{
  "id": 6,
  "login": "new-user",
  "referralCode": "A8BC7X21",
  "inviterId": 1
}
```

### Отправка заявки в друзья

```http
POST /api/v1/friend-requests
X-User-Id: 1
Content-Type: application/json

{
  "receiverId": 2
}
```

### Принятие заявки

```http
POST /api/v1/friend-requests/1/accept
X-User-Id: 2
```

Идентификатор заявки необходимо взять из ответа
на запрос её создания.

### Получение списка друзей

```http
GET /api/v1/me/friends
X-User-Id: 1
```

Дополнительные примеры: [HTTP Requests](docs/requests.http).

## Обработка ошибок

Ошибки возвращаются в едином JSON-формате.

```json
{
  "status": 409,
  "code": "ALREADY_FRIENDS",
  "message": "Users are already friends"
}
```

| HTTP-код | Назначение |
|---|---|
| 200 | Успешная операция |
| 204 | Успешное удаление |
| 400 | Некорректный запрос |
| 401 | Некорректная идентификация |
| 403 | Недостаточно прав |
| 404 | Ресурс не найден |
| 409 | Конфликт бизнес-правил |
| 500 | Внутренняя ошибка |

## Архитектура

Приложение представляет собой модульный монолит
с разделением на функциональные модули:

- User.
- Referral.
- Friendship.
- Common.

Каждый функциональный модуль использует послойную
архитектуру Controller — Service — Repository.

```mermaid
flowchart LR
    Client --> Router
    Router --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> PostgreSQL
```

Подробное описание архитектуры, модели данных,
транзакционности и конкурентной безопасности:

[Architecture](docs/architecture.md).

## Тестирование

В проекте реализованы модульные и интеграционные тесты.

Интеграционные тесты выполняют реальные HTTP-запросы
и используют изолированный экземпляр PostgreSQL,
создаваемый через Testcontainers.

Для запуска необходим работающий Docker.

```bash
mvn clean test
```

Набор тестов:

| Категория | Количество |
|---|---:|
| User and Referral integration tests | 10 |
| Friendship integration tests | 21 |
| Referral code generator unit tests | 2 |
| Всего | 33 |

Проверяются позитивные и негативные сценарии,
идемпотентность, права доступа, целостность данных
и конкурентное выполнение операций.

Результаты тестирования:

[Test Results](docs/test-results/).

## Структура проекта

```text
friends-referral-service/
├── docs/
│   ├── architecture.md
│   ├── openapi.yaml
│   ├── requests.http
│   └── test-results/
├── src/
│   ├── main/
│   │   ├── java/ru/hackathon/
│   │   │   ├── common/
│   │   │   ├── user/
│   │   │   ├── referral/
│   │   │   ├── friendship/
│   │   │   └── Application.java
│   │   └── resources/
│   │       ├── db/migration/
│   │       ├── application.properties
│   │       └── logback.xml
│   └── test/
├── Dockerfile
├── docker-compose.yml
├── .dockerignore
├── .gitignore
├── pom.xml
└── README.md
```

## Конфигурация

Основные параметры могут переопределяться
переменными окружения.

| Переменная | Назначение |
|---|---|
| SERVER_HOST | Адрес HTTP-сервера |
| SERVER_PORT | Порт HTTP-сервера |
| DB_URL | JDBC URL |
| DB_USERNAME | Пользователь PostgreSQL |
| DB_PASSWORD | Пароль PostgreSQL |
| DB_POOL_MAX_SIZE | Максимальный размер пула |
| DB_POOL_MIN_IDLE | Минимальное число свободных соединений |
| DB_POOL_CONNECTION_TIMEOUT | Таймаут получения соединения |

Пароли по умолчанию предназначены исключительно
для локальной демонстрации.

## Авторы

- Vladimir Fortushin — Backend Developer.

## Статус проекта

Основная бизнес-логика реализована.

Дополнительно реализованы исходящие заявки,
отмена заявок и защита от конкурентных операций.
