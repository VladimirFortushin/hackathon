# Архитектура сервиса

## 1. Архитектурный подход

Приложение реализовано в виде модульного монолита
с послойной архитектурой и разделением пакетов
по функциональным областям (Package by Feature).

Серверные фреймворки не используются.

HTTP-сервер реализован средствами стандартной
библиотеки Java — JDK HttpServer.

### 1.1. Отказоустойчивая архитектура кластера баз данных

СУБД PostgreSQL 18.6 была развернута в виде отказоустойчивого двухузлового кластера
под управлением Patroni.

В качестве хранилища состояний Patroni был развернут
двухузловой отказоустойчивый кластер etcd.

Технологические детали реализации описаны в [этом файле](./db.md).

## 2. Компонентная диаграмма

```mermaid
flowchart TD
    Client[HTTP Client] --> HTTP[JDK HttpServer]
    HTTP --> Router[Router]

    Router --> UC[UserController]
    Router --> RC[ReferralController]
    Router --> FC[FriendshipController]

    UC --> US[UserService]
    RC --> RS[ReferralService]
    FC --> FS[FriendshipService]

    US --> UR[UserRepository]
    US --> RR[ReferralRepository]
    RS --> UR
    RS --> RR

    FS --> UR
    FS --> FRR[FriendRequestRepository]
    FS --> FR[FriendshipRepository]

    UR --> DB[(PostgreSQL)]
    RR --> DB
    FRR --> DB
    FR --> DB

    US --> TM[TransactionManager]
    RS --> TM
    FS --> TM

    TM --> Pool[HikariCP]
    Pool --> DB
```

## 3. Функциональные модули

### User

- Регистрация пользователей.
- Проверка уникальности логина.
- Генерация персональных реферальных кодов.
- Получение информации о текущем пользователе.

### Referral

- Создание реферальной связи при регистрации.
- Получение персонального реферального кода.
- Получение списка приглашённых пользователей.

### Friendship

- Отправка заявок в друзья.
- Получение входящих и исходящих заявок.
- Принятие, отклонение и отмена заявок.
- Получение списка друзей.
- Удаление дружеских связей.

### Common

- Конфигурация приложения.
- Управление соединениями с БД.
- Управление транзакциями.
- HTTP-маршрутизация.
- JSON-сериализация.
- Идентификация пользователей.
- Централизованная обработка ошибок.

## 4. Модель данных

```mermaid
erDiagram

    USERS {
        bigint id PK
        varchar login UK
        varchar referral_code UK
        timestamptz created_at
    }

    REFERRALS {
        bigint id PK
        bigint inviter_id FK
        bigint invited_id FK,UK
        timestamptz created_at
    }

    FRIEND_REQUESTS {
        bigint id PK
        bigint sender_id FK
        bigint receiver_id FK
        varchar status
        timestamptz created_at
        timestamptz updated_at
    }

    FRIENDSHIPS {
        bigint user_id_1 PK,FK
        bigint user_id_2 PK,FK
        timestamptz created_at
    }

    USERS ||--o{ REFERRALS : invites
    USERS ||--o| REFERRALS : invited
    USERS ||--o{ FRIEND_REQUESTS : sends
    USERS ||--o{ FRIEND_REQUESTS : receives
    USERS ||--o{ FRIENDSHIPS : participant_1
    USERS ||--o{ FRIENDSHIPS : participant_2
```

## 5. Жизненный цикл заявки

```mermaid
stateDiagram-v2
    [*] --> pending
    pending --> accepted : accept
    pending --> rejected : reject
    pending --> cancelled : cancel

    accepted --> [*]
    rejected --> [*]
    cancelled --> [*]
```

Закрытые заявки сохраняются в базе данных.
Изменение конечного статуса запрещено.

Повторное выполнение того же действия возвращает
текущее состояние заявки без дополнительных изменений.

## 6. Транзакционность

Регистрация пользователя и создание реферальной
связи выполняются в одной транзакции.

Принятие заявки и создание дружеской связи
также выполняются атомарно.

TransactionManager управляет JDBC-соединением,
выполняет commit при успехе и rollback при ошибке.

## 7. Конкурентная безопасность

Для операций изменения дружеских связей используются
блокировки строк пользователей SELECT FOR UPDATE.

Блокировки приобретаются в порядке возрастания ID.

После получения блокировок повторно проверяется
актуальное состояние заявки.

Дополнительные гарантии обеспечиваются ограничениями БД:

- UNIQUE для логина и реферального кода.
- UNIQUE для приглашённого пользователя.
- Частичный уникальный индекс для pending-заявок.
- Составной первичный ключ таблицы friendships.
- CHECK для порядка идентификаторов участников дружбы.
- CHECK для допустимых статусов заявок.

Решение рассчитано на стандартный уровень изоляции
PostgreSQL READ COMMITTED.

## 8. Идемпотентность

Повторная отправка pending-заявки в том же направлении
возвращает существующую заявку.

Повторное принятие, отклонение или отмена заявки
не создаёт дополнительных изменений.

Повторное удаление дружбы возвращает HTTP 204.

Повторное принятие старой заявки после удаления
дружеской связи не восстанавливает дружбу.

## 9. Идентификация и права доступа

Для демонстрации используется заголовок X-User-Id.

При отсутствии или некорректности идентификатора
возвращается HTTP 401.

При попытке выполнить недоступное действие
возвращается HTTP 403.

Механизм не является полноценной production-аутентификацией.

## 10. Развёртывание

```mermaid
flowchart LR
    Client[HTTP Client] -->|8080| App[Java Application]
    App -->|JDBC 5432| PG[(PostgreSQL 17)]
    PG --> Volume[(Persistent Volume)]
```

Приложение и PostgreSQL запускаются в отдельных
Docker-контейнерах.

Flyway автоматически применяет миграции при старте.

Данные PostgreSQL сохраняются в постоянном Docker volume.

## 11. Ограничения и развитие

В текущей реализации не используются:

- Полноценная аутентификация.
- Frontend.
- Распределённый кеш.
- Брокер сообщений.
- Пагинация списков.
- Rate limiting.

Для текущего масштаба и требований проекта
достаточно модульного монолита и реляционной БД.
