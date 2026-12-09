# Database Design & ER Diagram — E-Services (`KT_ES_005`)

## 1. Database Overview
- **Database Name:** `e_services_db`
- **Engine:** MySQL 8.0 (InnoDB, UTF-8)
- **Schema Script:** `sql/schema.sql`

---

## 2. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    USERS ||--o{ ORDERS : places
    USERS ||--o{ FEEDBACKS : submits
    USERS ||--o{ RATINGS : gives
    CATEGORIES ||--o{ SERVICES : classifies
    SERVICES ||--o{ ORDERS : receives
    SERVICES ||--o{ FEEDBACKS : has
    SERVICES ||--o{ RATINGS : receives

    USERS {
        INT id PK
        VARCHAR full_name
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR phone
        VARCHAR location
        ENUM role "ADMIN | USER"
        TIMESTAMP created_at
    }

    CATEGORIES {
        INT id PK
        VARCHAR name UK
        VARCHAR description
    }

    SERVICES {
        INT id PK
        INT category_id FK
        VARCHAR title
        TEXT description
        VARCHAR provider_name
        VARCHAR provider_contact
        DECIMAL cost
        ENUM quality_tier "BASIC | STANDARD | PREMIUM"
        VARCHAR location
        TIMESTAMP created_at
    }

    ORDERS {
        INT id PK
        INT user_id FK
        INT service_id FK
        ENUM order_type "ORDER | CONTACT_REQUEST"
        VARCHAR notes
        ENUM status "PENDING | CONFIRMED | COMPLETED | CANCELLED"
        TIMESTAMP created_at
    }

    FEEDBACKS {
        INT id PK
        INT user_id FK
        INT service_id FK
        TEXT comment
        TIMESTAMP created_at
    }

    RATINGS {
        INT id PK
        INT user_id FK
        INT service_id FK
        TINYINT score "1 to 5"
        VARCHAR review
        TIMESTAMP created_at
    }
```

---

## 3. Data Dictionary & Constraints

### `users`
- Primary Key: `id` (`AUTO_INCREMENT`)
- Unique Key: `email`
- Role Constraint: `ENUM('ADMIN', 'USER')` defaulting to `'USER'`

### `categories`
- Primary Key: `id` (`AUTO_INCREMENT`)
- Unique Key: `name` (seeded with Electrical, Electronics, Civil Works, Carpentry Works, Sanitary Works, Software, Hardware, Interior Decorators)

### `services`
- Primary Key: `id` (`AUTO_INCREMENT`)
- Foreign Key: `category_id -> categories(id)` (`ON DELETE CASCADE`)
- Quality Constraint: `ENUM('BASIC', 'STANDARD', 'PREMIUM')`

### `orders`
- Primary Key: `id` (`AUTO_INCREMENT`)
- Foreign Keys: `user_id -> users(id)`, `service_id -> services(id)` (`ON DELETE CASCADE`)
- Type/Status Constraints: `order_type` (`ORDER`, `CONTACT_REQUEST`), `status` (`PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`)

### `feedbacks`
- Primary Key: `id` (`AUTO_INCREMENT`)
- Foreign Keys: `user_id -> users(id)`, `service_id -> services(id)` (`ON DELETE CASCADE`)

### `ratings`
- Primary Key: `id` (`AUTO_INCREMENT`)
- Composite Unique Key: `unique_user_service_rating (user_id, service_id)` — ensures one active rating per user per service (supports `ON DUPLICATE KEY UPDATE`).
- Check Constraint: `score BETWEEN 1 AND 5`
