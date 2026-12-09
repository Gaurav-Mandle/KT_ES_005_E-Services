# Architecture & UML Diagrams — E-Services (`KT_ES_005`)

## 1. Layered System Architecture

```mermaid
flowchart TB
    subgraph Client["Presentation Layer"]
        WEB["Web Browser UI\n(web/index.html, styles.css, app.js)"]
        CLI["Console Client\n(cli/ConsoleApp.java)"]
    end

    subgraph Transport["Web / API Layer"]
        HTTP["EServicesServer\n(com.sun.net.httpserver.HttpServer)\nSession Auth + REST /api/*"]
    end

    subgraph Business["Service & Data Structures Layer"]
        ENGINE["EServiceEngine\n(Validation, Auth, Orchestration)"]
        TRIE["ServiceTrie\n(Prefix Autocomplete)"]
        INDEX["CategoryHashIndex\n(HashMap + TreeMap Cost BST)"]
        HEAP["TopRatedPriorityQueue\n(Max-Heap Ranking)"]
        LIST["RecentActivityLinkedList\n(Bounded LinkedList)"]
    end

    subgraph Data["Data Access & Persistence Layer"]
        DAOS["JDBC DAOs\n(UserDAO, CategoryDAO, ServiceDAO,\nOrderDAO, FeedbackDAO, RatingDAO)"]
        DB["DBConnection\n(MySQL Connector/J 9.7.0)"]
        MYSQL[("MySQL 8.0\ne_services_db")]
    end

    WEB -->|HTTP / JSON| HTTP
    HTTP --> ENGINE
    CLI --> ENGINE
    ENGINE --> TRIE
    ENGINE --> INDEX
    ENGINE --> HEAP
    ENGINE --> LIST
    ENGINE --> DAOS
    DAOS --> DB
    DB --> MYSQL
```

---

## 2. Use-Case Diagram

```mermaid
flowchart LR
    U(["Regular User"])
    A(["Administrator"])

    UC1(["Register & Login"])
    UC2(["Search & Filter Services\n(Category, Cost, Location, Quality)"])
    UC3(["View Top-Rated Services"])
    UC4(["Order Service / Contact Provider"])
    UC5(["Submit Feedback"])
    UC6(["Rate Service Provider (1-5 Stars)"])
    UC7(["Add Categories"])
    UC8(["Add / Delete Services"])
    UC9(["Manage Order Statuses"])

    U --> UC1
    U --> UC2
    U --> UC3
    U --> UC4
    U --> UC5
    U --> UC6

    A --> UC1
    A --> UC2
    A --> UC7
    A --> UC8
    A --> UC9
```

---

## 3. Core Class Diagram

```mermaid
classDiagram
    class EServicesServer {
        -EServiceEngine engine
        -Map~String, User~ sessions
        +start()
        +stop()
    }

    class EServiceEngine {
        -UserDAO userDAO
        -CategoryDAO categoryDAO
        -ServiceDAO serviceDAO
        -OrderDAO orderDAO
        -FeedbackDAO feedbackDAO
        -RatingDAO ratingDAO
        -ServiceTrie serviceTrie
        -CategoryHashIndex categoryIndex
        -TopRatedPriorityQueue topRatedQueue
        -RecentActivityLinkedList recentActivity
        +register(...) User
        +login(email, password) User
        +searchServices(...) List~ServiceItem~
        +autocomplete(prefix, limit) List~ServiceItem~
        +getTopRated(limit, category) List~ServiceItem~
        +placeOrder(...) ServiceOrder
        +submitFeedback(...) Feedback
        +submitRating(...) void
    }

    class ServiceTrie {
        +rebuild(services)
        +insert(item)
        +searchByPrefix(prefix, limit) List~ServiceItem~
    }

    class CategoryHashIndex {
        +rebuild(services)
        +filter(category, location, minCost, maxCost, qualityTier) List~ServiceItem~
    }

    class TopRatedPriorityQueue {
        +rebuild(services)
        +getTopN(n, categoryName) List~ServiceItem~
    }

    class RecentActivityLinkedList {
        +record(entry)
        +getAll() List~String~
    }

    class User {
        +int id
        +String fullName
        +String email
        +Role role
    }

    class ServiceItem {
        +int id
        +int categoryId
        +String title
        +String providerName
        +double cost
        +QualityTier qualityTier
        +String location
        +double avgRating
    }

    EServicesServer --> EServiceEngine
    EServiceEngine --> ServiceTrie
    EServiceEngine --> CategoryHashIndex
    EServiceEngine --> TopRatedPriorityQueue
    EServiceEngine --> RecentActivityLinkedList
    EServiceEngine ..> User
    EServiceEngine ..> ServiceItem
```

---

## 4. Sequence Diagram — Search, Order & Rate Service

```mermaid
sequenceDiagram
    actor User
    participant UI as Web UI (app.js)
    participant Server as EServicesServer
    participant Engine as EServiceEngine
    participant DS as Trie / HashIndex / Heap
    participant DAO as JDBC DAOs
    participant DB as MySQL

    User->>UI: Type keyword & apply Category/Cost/Location filters
    UI->>Server: GET /api/services?...
    Server->>Engine: searchServices(...)
    Engine->>DS: filter() + searchByPrefix()
    DS-->>Engine: Matching ServiceItems
    Engine-->>Server: JSON List
    Server-->>UI: 200 OK

    User->>UI: Click Order / Contact Provider
    UI->>Server: POST /api/orders
    Server->>Engine: placeOrder(userId, serviceId, type, notes)
    Engine->>DAO: orderDAO.create(...)
    DAO->>DB: INSERT INTO orders
    DB-->>DAO: Generated Order ID
    DAO-->>Engine: ServiceOrder
    Engine-->>Server: Created Order
    Server-->>UI: 201 Created

    User->>UI: Submit 5-star Rating
    UI->>Server: POST /api/ratings
    Server->>Engine: submitRating(userId, serviceId, 5, review)
    Engine->>DAO: ratingDAO.upsert(...)
    DAO->>DB: INSERT ... ON DUPLICATE KEY UPDATE
    Engine->>DAO: refreshIndexes()
    Engine->>DS: Rebuild Trie, HashIndex, Max-Heap
    Server-->>UI: 200 OK
```
