# Project Abstract Document — E-Services (`KT_ES_005`)

## 1. Project Identification
- **Project ID:** `KT_ES_005`
- **Project Title:** E-Services (Web-Based Multi-Category Services Marketplace)
- **Technology Stack:** Java 21, JDBC, Custom Data Structures, MySQL 8.0, Embedded `HttpServer`, HTML5/CSS3/JavaScript

---

## 2. Problem Statement
Finding reliable local service providers across domains such as Electrical, Electronics, Civil Works, Carpentry Works, Sanitary Works, Software, Hardware, and Interior Decoration is often fragmented and lacks transparent cost, quality, and rating information. Users struggle to compare providers by location and budget, while administrators lack a centralized system to manage service listings and track customer orders and feedback.

---

## 3. Proposed Solution & Objectives
**E-Services (`KT_ES_005`)** is a web-based application (with an optional console client) that connects registered users with verified service providers across multiple categories, cost ranges, and quality tiers (`BASIC`, `STANDARD`, `PREMIUM`).

### Key Objectives
1. **Role-Based Access:** Support two user roles — **Regular User (`USER`)** and **Administrator (`ADMIN`)** — with SHA-256 password hashing and session-based authentication.
2. **Fast Multi-Criteria Discovery:** Combine MySQL persistence (via JDBC) with in-memory Data Structures (`ServiceTrie`, `CategoryHashIndex`, `TopRatedPriorityQueue`, `RecentActivityLinkedList`) for instant prefix autocomplete, category/location/cost/quality filtering, and top-rated rankings.
3. **Service Ordering & Provider Contact:** Enable regular users to place a service order (`ORDER`) or send a direct provider inquiry (`CONTACT_REQUEST`) and track order status (`PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`).
4. **Feedback & Ratings:** Allow users to submit post-service feedback comments and rate service providers on a 1–5 star scale (with automatic average rating aggregation).
5. **Centralized Administration:** Allow administrators to add new categories, add/remove service listings, and manage customer order statuses.

---

## 4. Functional Modules
| Module | Description |
|---|---|
| **a) Registration and Login** | User self-registration (`USER` role), email/password login, session cookie management, and logout. |
| **b) Search Services** | Filter by Category, Location, Min/Max Cost, Quality Tier, keyword prefix autocomplete, and Top-Rated leaderboard. |
| **c) Feedback** | Submit and view service-specific user feedback comments. |
| **d) Administration** | Admin dashboard to create categories, add/delete services, and update order statuses. |
| **e) Ratings** | 1–5 star rating and review system per user per service, dynamically updating provider rankings. |

---

## 5. System Requirements
- **Runtime:** Java Development Kit (JDK) 21+
- **Database:** MySQL Server 8.0+ with `mysql-connector-j-9.7.0.jar`
- **Client:** Any modern web browser (`http://localhost:8080`) or terminal (`ConsoleApp`)
