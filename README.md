# Friends & Referral Service

Backend-сервис друзей и реферальных приглашений, разработанный в рамках хакатона.

Сервис предоставляет REST API для регистрации пользователей, реферальных приглашений, управления заявками в друзья и дружескими связями.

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

Spring Framework, Spring Boot и другие серверные фреймворки не используются.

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

Приложение будет доступно по адресу: http://localhost:8080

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

Миграции базы данных и создание демонстрационных пользователей выполняются автоматически при запуске.

### Остановка

```bash
docker compose down
```

Данные PostgreSQL сохраняются между перезапусками.

Для полного сброса базы данных:

```bash
docker compose down -v
```

**Внимание:** данная команда удаляет все сохранённые данные.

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

Это упрощённый механизм идентификации для демонстрации бизнес-логики, а не полноценная аутентификация.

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

### Настройка Bruno

Создайте окружение `Local`, Auth — `None`.

| Переменная | Пример значения | Назначение |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | Адрес сервиса |
| `userId` | `1` | ID текущего пользователя (в примерах отправитель) |
| `receiverId` | `2` | ID получателя заявки |
| `friendId` | `2` | ID удаляемого друга |
| `requestId` | `1` | ID заявки; заменить фактическим ID из ответа |
| `referralCode` | `DEMO0001` | Код пригласившего пользователя |

В Bruno метод и URL задаются отдельно, заголовки — во вкладке Headers, JSON — во вкладке Body. Если тело не приведено, выберите Body → None. Для JSON используйте `Content-Type: application/json`.

Ответы ниже иллюстративные: ID, даты, коды и содержимое списков зависят от состояния БД. Для повторной регистрации используйте новый логин. Принятие, отклонение и отмена — альтернативные сценарии для разных открытых заявок, а не последовательные операции над одной заявкой.

### 01. Health Check

```http
GET {{baseUrl}}/health
```

Пример ответа **200 OK**:

```json
{
  "status": "UP"
}
```

### 02. Register User (регистрация без приглашения)

```http
POST {{baseUrl}}/api/v1/users
Content-Type: application/json

{
  "login": "user6"
}
```

Пример ответа **200 OK**:

```json
{
  "id": 6,
  "login": "user6",
  "referralCode": "A8BC7X21",
  "inviterId": null
}
```

### 03. Register User With Referral

```http
POST {{baseUrl}}/api/v1/users
Content-Type: application/json

{
  "login": "user7",
  "referralCode": "{{referralCode}}"
}
```

Пример ответа **200 OK**:

```json
{
  "id": 7,
  "login": "user7",
  "referralCode": "B9KL2M45",
  "inviterId": 1
}
```

### 04. Get Current User

```http
GET {{baseUrl}}/api/v1/me
X-User-Id: {{userId}}
```

Пример ответа **200 OK**:

```json
{
  "id": 1,
  "login": "U1"
}
```

### 05. Get Referral Code

```http
GET {{baseUrl}}/api/v1/me/referral-code
X-User-Id: {{userId}}
```

Пример ответа **200 OK**:

```json
{
  "referralCode": "DEMO0001"
}
```

### 06. Get Invited Users

```http
GET {{baseUrl}}/api/v1/me/referrals
X-User-Id: {{userId}}
```

Пример ответа **200 OK**:

```json
{
  "total": 1,
  "items": [
    {
      "id": 7,
      "login": "user7"
    }
  ]
}
```

### 07. Send Friend Request

Отправитель U1 создаёт заявку для U2.

```http
POST {{baseUrl}}/api/v1/friend-requests
Content-Type: application/json
X-User-Id: {{userId}}

{
  "receiverId": {{receiverId}}
}
```

Пример ответа **200 OK**:

```json
{
  "id": 1,
  "senderId": 1,
  "receiverId": 2,
  "status": "pending",
  "createdAt": "2026-12-14T06:30:00Z",
  "updatedAt": "2026-12-14T06:30:00Z"
}
```

Для автоматического сохранения ID заявки добавьте в Scripts → Post Response:

```javascript
if (res.getStatus() === 200) {
    bru.setVar("requestId", res.getBody().id);
}
```

### 08. Get Incoming Friend Requests

Запрос выполняется от лица получателя U2.

```http
GET {{baseUrl}}/api/v1/friend-requests/incoming
X-User-Id: {{receiverId}}
```

Пример ответа **200 OK**:

```json
[
  {
    "id": 1,
    "senderId": 1,
    "receiverId": 2,
    "status": "pending",
    "createdAt": "2026-12-14T06:30:00Z",
    "updatedAt": "2026-12-14T06:30:00Z"
  }
]
```

### 09. Get Outgoing Friend Requests

Запрос выполняется от лица отправителя U1.

```http
GET {{baseUrl}}/api/v1/friend-requests/outgoing
X-User-Id: {{userId}}
```

Пример ответа **200 OK**:

```json
[
  {
    "id": 1,
    "senderId": 1,
    "receiverId": 2,
    "status": "pending",
    "createdAt": "2026-12-14T06:30:00Z",
    "updatedAt": "2026-12-14T06:30:00Z"
  }
]
```

### 10. Accept Friend Request

Только получатель может принять открытую заявку. После принятия можно проверить список друзей (пример 13).

```http
POST {{baseUrl}}/api/v1/friend-requests/{{requestId}}/accept
X-User-Id: {{receiverId}}
```

Пример ответа **200 OK**:

```json
{
  "id": 1,
  "senderId": 1,
  "receiverId": 2,
  "status": "accepted",
  "createdAt": "2026-12-14T06:30:00Z",
  "updatedAt": "2026-12-14T06:35:00Z"
}
```

### 11. Reject Friend Request

Для отклонения создайте отдельную открытую заявку (например, U1 → U3, установив `receiverId=3` и сохранив новый `requestId`).

```http
POST {{baseUrl}}/api/v1/friend-requests/{{requestId}}/reject
X-User-Id: {{receiverId}}
```

Пример ответа **200 OK**:

```json
{
  "id": 1,
  "senderId": 1,
  "receiverId": 2,
  "status": "rejected",
  "createdAt": "2026-12-14T06:30:00Z",
  "updatedAt": "2026-12-14T06:35:00Z"
}
```

### 12. Cancel Friend Request

Для отмены создайте отдельную открытую заявку (например, U1 → U4). Отменять может только отправитель.

```http
POST {{baseUrl}}/api/v1/friend-requests/{{requestId}}/cancel
X-User-Id: {{userId}}
```

Пример ответа **200 OK**:

```json
{
  "id": 1,
  "senderId": 1,
  "receiverId": 2,
  "status": "cancelled",
  "createdAt": "2026-12-14T06:30:00Z",
  "updatedAt": "2026-12-14T06:35:00Z"
}
```

### 13. Get Friends

Выполните после принятия заявки U1 → U2. Для проверки симметрии выполните запрос также от лица U2.

```http
GET {{baseUrl}}/api/v1/me/friends
X-User-Id: {{userId}}
```

Пример ответа **200 OK**:

```json
[
  {
    "id": 2,
    "login": "U2"
  }
]
```

### 14. Delete Friend

В URL передаётся ID друга, а не заявки. Повторное удаление возвращает 204.

```http
DELETE {{baseUrl}}/api/v1/me/friends/{{friendId}}
X-User-Id: {{userId}}
```

Ожидаемый ответ: **204 No Content** (без тела).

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
| 204 | Успешное удаление без тела ответа |
| 400 | Некорректный запрос |
| 401 | Некорректная идентификация |
| 403 | Недостаточно прав |
| 404 | Ресурс не найден |
| 405 | HTTP-метод не поддерживается |
| 409 | Конфликт бизнес-правил |
| 413 | Слишком большое тело запроса |
| 500 | Внутренняя ошибка |

### Проверочные сценарии для Bruno

Каждый сценарий требует соответствующего начального состояния. Для операций с заявками используйте фактический `requestId`. Если не указано иное, отправитель — U1, получатель — U2, третий пользователь — U3. Для запросов с JSON добавляйте `Content-Type: application/json`.

| Сценарий | Запрос и условия | HTTP | Код приложения / результат |
|---|---|---:|---|
| Duplicate Login | `POST /api/v1/users`, body `{"login":"U1"}` | 409 | `LOGIN_ALREADY_EXISTS` |
| Invalid Referral Code | `POST /api/v1/users`, body `{"login":"invalid-referral-user","referralCode":"ZZZZ9999"}` (новый логин) | 400 | `INVALID_REFERRAL_CODE` |
| Missing User Identity | `GET /api/v1/me` без `X-User-Id` | 401 | `UNAUTHORIZED` |
| Unknown User Identity | `GET /api/v1/me`, `X-User-Id: 999999` | 401 | `UNAUTHORIZED` |
| Self Friend Request | `POST /api/v1/friend-requests`, `X-User-Id: 1`, body `{"receiverId":1}` | 400 | `SELF_FRIEND_REQUEST` |
| Unknown Receiver | `POST /api/v1/friend-requests`, `X-User-Id: 1`, body `{"receiverId":999999}` | 404 | `USER_NOT_FOUND` |
| Duplicate Pending Request | Повторить `POST /api/v1/friend-requests`, `X-User-Id: 1`, body `{"receiverId":2}`, пока заявка открыта | 200 | Тот же ID заявки, `pending` |
| Opposite Friend Request | При открытой U1 → U2: `POST /api/v1/friend-requests`, `X-User-Id: 2`, body `{"receiverId":1}` | 409 | `OPPOSITE_REQUEST_EXISTS` |
| Forbidden Acceptance | `POST /api/v1/friend-requests/{{requestId}}/accept`, `X-User-Id: 3` | 403 | `FORBIDDEN` |
| Forbidden Cancellation | `POST /api/v1/friend-requests/{{requestId}}/cancel`, `X-User-Id: 2` | 403 | `FORBIDDEN` |
| Unknown Friend Request | `POST /api/v1/friend-requests/999999/accept`, `X-User-Id: 2` (ID заявки не существует) | 404 | `FRIEND_REQUEST_NOT_FOUND` |
| Already Friends | После принятия: `POST /api/v1/friend-requests`, `X-User-Id: 1`, body `{"receiverId":2}` | 409 | `ALREADY_FRIENDS` |
| Reject Accepted Request | `POST /api/v1/friend-requests/{{requestId}}/reject`, `X-User-Id: 2`, заявка `accepted` | 409 | `REQUEST_ALREADY_CLOSED` |
| Repeated Acceptance | Повторить `POST /api/v1/friend-requests/{{requestId}}/accept`, `X-User-Id: 2` | 200 | `accepted`, без дублирования дружбы |
| Repeated Deletion | Дважды `DELETE /api/v1/me/friends/2`, `X-User-Id: 1` | 204 | Без тела ответа |

Значение `999999` предполагается отсутствующим в демонстрационной БД. Сценарии с HTTP 200 и 204 проверяют идемпотентность и не являются ошибками.

Пример автоматической проверки во вкладке Tests в Bruno (Duplicate Login):

```javascript
test("Duplicate login returns 409", function () {
    expect(res.getStatus()).to.equal(409);
    expect(res.getBody().code).to.equal("LOGIN_ALREADY_EXISTS");
});
```

## Архитектура

Приложение представляет собой модульный монолит с разделением на функциональные модули:

- User.
- Referral.
- Friendship.
- Common.

Каждый функциональный модуль использует послойную архитектуру Controller — Service — Repository.

Подробное описание архитектуры, модели данных, транзакционности и конкурентной безопасности: [docs/architecture.md](docs/architecture.md).

## Тестирование

В проекте реализованы модульные и интеграционные тесты.

Интеграционные тесты выполняют реальные HTTP-запросы и используют изолированный экземпляр PostgreSQL, создаваемый через Testcontainers.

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

Проверяются позитивные и негативные сценарии, идемпотентность, права доступа, целостность данных и конкурентное выполнение операций.

Результаты тестирования: [Test Results](docs/test-results/).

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

Основные параметры могут переопределяться переменными окружения.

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

Пароли по умолчанию предназначены исключительно для локальной демонстрации.
