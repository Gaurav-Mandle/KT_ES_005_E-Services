# E-Services (`KT_ES_005`)

Web-based Services Marketplace built with **Java 21**, **JDBC**, **Custom Data Structures**, **MySQL**, and an embedded HTTP server + responsive web frontend.

## Tech Stack & Data Structures
- **Java 21 + `com.sun.net.httpserver.HttpServer`** (zero external web framework dependencies)
- **MySQL + JDBC** (`lib/mysql-connector-j-9.7.0.jar`)
- **Data Structures** (`src/com/eservices/datastructures/`):
  - `ServiceTrie` — Prefix Trie for O(L + K) autocomplete and keyword search across titles, providers, and categories.
  - `CategoryHashIndex` — `HashMap` inverted indexes (category, location) + `TreeMap` (Red-Black BST) for O(log N) cost-range filtering.
  - `TopRatedPriorityQueue` — Max-Heap (`PriorityQueue`) ranking services by average rating, rating count, and cost.
  - `RecentActivityLinkedList` — Bounded doubly-linked list (`LinkedList`) tracking recent searches and user/admin activity.

## Modules
1. **Registration & Login** (`/api/auth/register`, `/api/auth/login`, `/api/auth/logout`)
2. **Search Services** (`/api/services`, `/api/services/autocomplete`, `/api/services/top-rated`)
3. **Orders & Provider Contact** (`/api/orders`, `/api/orders/my`)
4. **Feedback** (`/api/feedback`)
5. **Ratings** (`/api/ratings`)
6. **Administration** (`/api/admin/categories`, `/api/admin/services`, `/api/admin/orders`)

## Setup & Run
1. **Start MySQL** (e.g., Windows service `MySQL80`) and import the schema + seed data:
   ```sql
   SOURCE sql/schema.sql;
   ```
2. **Configure DB credentials** in `config/db.properties` (defaults: `root` / `root` on `localhost:3306/e_services_db`, port `8080`).
3. **Build & Run Web Server**:
   ```bat
   run-server.bat
   ```
   Open `http://localhost:8080` in your browser.
4. **Optional Console Client**:
   ```bat
   run-cli.bat
   ```

## Demo Accounts (from `sql/schema.sql`)
- **Admin**: `admin@eservices.com` / `admin123`
- **Regular User**: `rahul@example.com` / `user123`
