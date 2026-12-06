# BizFlow — Mobile Application for Business Management

BizFlow is a full-stack mobile business management platform built for CSCI 5308 (Group 05). It combines a **Spring Boot 4 (Java 21) REST API** backed by **MySQL 8 / MariaDB & Liquibase** with a **React Native (TypeScript)** mobile client supporting Android phones and tablet split-pane layouts.

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Documentation & Setup Guides](#documentation--setup-guides)
  - [Dependencies Summary](#dependencies-summary)
  - [Quick Start & Deployment](#quick-start--deployment)
- [Usage Scenarios](#usage-scenarios)
- [Test-Driven Development (TDD) Evidence](#test-driven-development-tdd-evidence)
- [Design Principles & Software Quality Metrics](#design-principles--software-quality-metrics)
- [Code Smell Analysis Reports](#code-smell-analysis-reports)
- [AI Usage Disclosure](#ai-usage-disclosure)

---

## Architecture Overview

```text
group05/
├── backend/                 # Spring Boot 4.1.1 (Java 21), MySQL 8 / MariaDB, Liquibase, OpenAPI/Swagger
│   ├── src/main/java/com/bizflow/bizflow/
│   │   ├── config/          # Security, JWT, RateLimitFilter, GoogleAuthConfig, OpenAPI
│   │   ├── controller/      # 18 REST controllers (/api/v1/* and /api/inventory/*)
│   │   ├── service/         # Service interfaces & domain services
│   │   ├── service/impl/    # Business logic implementations
│   │   ├── repository/      # Spring Data JPA & JDBC repositories
│   │   ├── entity/          # JPA entities & auth models
│   │   ├── dto/             # Immutable Java record request/response DTOs
│   │   └── exception/       # Custom exceptions & @RestControllerAdvice handlers
│   └── README.md            # Backend dependencies, DB/Liquibase, Mailpit, Google OAuth, tests & Docker deploy
├── frontend/                # React Native 0.87 (TypeScript 6), React Navigation 7, Jest
│   ├── src/
│   │   ├── theme/           # Design tokens (colors, typography, spacing, shadows)
│   │   ├── utils/           # Pure helpers (JWT decoding, validation, JSON parsing, formatting)
│   │   ├── services/        # Authenticated API clients & Google Sign-In adapter
│   │   ├── hooks/           # Custom hooks (useResponsive, useAlerts, useGoogleSignIn)
│   │   ├── context/         # AuthContext, ExpensesContext
│   │   ├── components/      # Shared UI primitives (PickerModal, SelectField, Screen, etc.) & SVG charts (LineChart, BarChart)
│   │   ├── screens/         # Feature screens (Auth, Home, Inventory, Expenses, Equipment, Audit, Analysis, Alerts, Profile, Settings)
│   │   └── navigation/      # RootNavigator & route definitions
│   └── README.md            # Frontend dependencies, .env setup, Metro/Android run, lint/tests & API notes
├── .gitlab-ci.yml           # GitLab CI/CD pipeline (backend + frontend)
├── docker-compose.yml       # Dev (:9091) and Prod (:9090) backend container definitions
├── deploy.sh                # Automated VM deployment script (build JAR -> SCP -> Docker Compose)
└── .env.example             # Server environment variable template
```

---

## Documentation & Setup Guides

Component-specific dependencies, installation commands, local run instructions, testing, and deployment details are organized into dedicated guides:

- **[Backend Setup, Testing & Deployment Guide (`backend/README.md`)](backend/README.md)** — JDK 21, MySQL 8 / MariaDB (Liquibase supports both, including the school-hosted MariaDB servers), Mailpit local SMTP, Google Sign-In OAuth, Maven tests, and Docker Compose VM deployment (`./deploy.sh`).
- **[Frontend Setup, Testing & Android Guide (`frontend/README.md`)](frontend/README.md)** — Node `>= 22.13`, Android Studio/SDK, `.env` configuration, Metro bundler, running on Android, ESLint/TypeScript/Jest checks, and module API integration notes.

### Dependencies Summary

| Layer | Required Tools | Detailed Install & Config Guide |
| :--- | :--- | :--- |
| **Backend** | JDK 21, MySQL 8.x or MariaDB, Docker & Compose, Mailpit *(optional)*, Maven wrapper (`./mvnw`) | [backend/README.md — Prerequisites](backend/README.md#1-prerequisites--installation) |
| **Frontend** | Node.js `>= 22.13` & npm, Watchman *(macOS)*, Android Studio & Android SDK 34+ | [frontend/README.md — Prerequisites](frontend/README.md#1-prerequisites--installation) |

### Quick Start & Deployment

1. **Clone the repository:**
   ```bash
   git clone https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05.git
   cd group05
   ```
2. **Start the Backend API (`http://localhost:9090`):** Follow [backend/README.md](backend/README.md#running-the-application) to configure your MySQL/MariaDB credentials and run `./mvnw spring-boot:run`.
3. **Start the Android Frontend:** Follow [frontend/README.md](frontend/README.md#running-the-application) to copy `frontend/.env.example` to `frontend/.env`, run `npm install`, start Metro (`npm start`), and launch Android (`npm run android`).
4. **Run Automated Tests:** See [backend/README.md — Running Tests](backend/README.md#running-tests) and [frontend/README.md — Testing, Linting & Type Checking](frontend/README.md#testing-linting--type-checking).
5. **Deploy Backend to the Dalhousie VM (`dev` `:9091` / `prod` `:9090`):** Follow [backend/README.md — Deploying with Docker Compose](backend/README.md#deploying-with-docker-compose) using `./deploy.sh [dev|prod]`.

---

## Usage Scenarios

*Note: Each registered user account is mapped 1:1 to its own business workspace (multi-user RBAC administration was deferred from the current release scope).*

### Scenario 1: Business Owner Sign-Up, Login, Google Sign-In, Password Reset & Account Profile
- **Actor:** Business Owner
- **Preconditions:** Backend API and MySQL/MariaDB are running; Mailpit (or SMTP) is running for password reset emails.
- **Steps:**
  1. Open BizFlow and tap **Sign Up**. Enter business name, full name, email, and a strong password, then submit.
  2. Verify automatic sign-in with JWT access/refresh tokens stored securely and navigation to the **Home Dashboard** (`HomeScreen`), where module cards (Inventory, Expenses, Equipment, Audit, Analysis) are displayed.
  3. Open **Profile** (`ProfileScreen`) to view account/business information and **Settings** (`SettingsScreen`) to access account settings and notification history.
  4. *(Google Sign-In)* From **Login**, tap **Continue with Google**, select a Google account, and verify the backend validates the Google ID token (`POST /api/v1/auth/google`) and issues BizFlow tokens.
  5. *(Password Reset)* From **Login**, tap **Forgot Password**, enter a registered email (`POST /api/v1/auth/password/forgot`), retrieve the 6-digit OTP from Mailpit (`http://localhost:8025`), enter the OTP and a new password (`POST /api/v1/auth/password/reset`), and confirm previous tokens are revoked while the new password succeeds.
- **Expected Result:** Authenticated session is established for the user's business with dashboard navigation, profile, and settings accessible; invalid credentials or rate-limited requests return structured `401`/`429` error responses.

### Scenario 2: Inventory Management & Stock Transactions
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Inventory** (`InventoryList`) and use the search bar and filters to locate items by name/category.
  2. Tap **Add Item** (`AddEditItem`), enter item name, numeric SKU (pack size), unit, category, initial quantity, and minimum stock threshold, then save (`POST /api/inventory/items`). Confirm an opening stock transaction is recorded automatically.
  3. Open an item's detail view (`InventoryItemDetail`) to **Edit** item metadata (`PUT /api/inventory/items/{id}`) or perform stock movements:
     - **Receive Stock** (`POST /api/inventory/items/{id}/receive`) — adds whole-number quantity and records unit cost/supplier.
     - **Remove Stock** (`POST /api/inventory/items/{id}/remove`) — deducts quantity with a removal reason (`CONSUMPTION`, `SPOILAGE`, etc.) and optional note; rejects removals exceeding available stock.
     - **Adjust Stock** (`POST /api/inventory/items/{id}/adjust`) — reconciles physical count with a reason, recording previous and new quantities.
  4. Open **Inventory History** (`InventoryHistory`) and filter transactions by item or transaction type (`GET /api/inventory/transactions`).
- **Expected Result:** Search/filter, item edits, and stock movements work atomically; invalid/negative inputs are rejected; and all transactions appear newest-first with SKU, unit, timestamp, and recording user.

### Scenario 3: Equipment & Multi-Category Expense Tracking
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Equipment** (`EquipmentScreen`), add a new piece of equipment (name, company, cost), and verify it persists (`POST /api/v1/equipment` & `GET /api/v1/equipment`).
  2. From **Home**, open **Expenses** (`ExpensesScreen`) and switch between **Inventory**, **Maintenance**, and **Other** tabs:
     - **Add Inventory Expense:** Select an inventory item (read-only current quantity fetched from API), enter unit cost and purchase date, preview the calculated total, and save (`POST /api/v1/expenses/inventory`).
     - **Add Maintenance Expense:** Select the equipment created in Step 1, enter repair date, amount, and description, and save (`POST /api/v1/expenses/maintenance`).
     - **Add Other Expense:** Enter custom expense details and save.
  3. Tap any existing expense to open **Edit Expense** (`EditExpenseScreen`), modify fields, and save (`PUT /api/v1/expenses/{id}`).
  4. Filter inventory expenses by month (`YYYY-MM`) and inspect **Expense History** (`ExpenseHistoryScreen`).
- **Expected Result:** All expense categories persist scoped to the user's business, failed saves preserve form inputs with error feedback, and totals match server-side calculations.

### Scenario 4: Real-Time Low-Stock / Out-of-Stock Alerts & Notification History
- **Actor:** Business Owner
- **Steps:**
  1. Remove or adjust stock on an inventory item so its quantity drops at or below its `minLevel` (or reaches `0`).
  2. Return to **Home** and observe the pulsating bell icon with an unread badge count in `HomeHeader`.
  3. Tap the bell icon to open the **Alerts Panel** (`AlertsPanel`), distinguishing **New** vs. **Earlier** alerts; dismiss an alert and verify dismissal persists.
  4. Navigate to **Settings → Notification History** (`NotificationHistoryScreen`) and filter historical alerts by date range and product type (`GET /api/v1/alerts`).
- **Expected Result:** `InventoryAlertNotifier` automatically emits low-stock / out-of-stock alerts on stock changes, and read/dismiss states persist cleanly for the business account.

### Scenario 5: Audit Reports (PDF Upload, Manual Entry & Report Viewing)
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Audit** (`AuditScreen`), which loads saved business audit reports (`GET /api/v1/audit/reports`).
  2. Tap **Upload PDF** (`AuditUploadScreen`), select a PDF report from the device, and upload it (`POST /api/v1/audit/reports/pdf`), where Apache PDFBox validates and extracts report metadata server-side.
  3. Alternatively, use **Manual Entry** (`AuditManualEntryScreen`) to enter audit details in the UI.
  4. Select any saved report from the list to inspect its details in `AuditReportDetailsScreen`.
- **Expected Result:** Uploaded PDF reports are validated, parsed, persisted in the database, and listed across sessions alongside report details.

### Scenario 6: Business Analytics
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Analysis** (`AnalysisScreen`).
  2. Open **Stock Consumption** (`StockConsumptionScreen`), select a date range and group by day, week, or month. Search the turnover ranking and select an item to inspect its interactive `LineChart` (`GET /api/v1/analysis/consumption` and `GET /api/v1/analysis/consumption/items`).
  3. Open **Procurement Spending** (`ProcurementSpendingScreen`), choose a date range, and inspect total spend and `BarChart` breakdowns by supplier and category (`GET /api/v1/analysis/procurement`).
  4. Open **Forecasting** (`ForecastScreen`), choose the depletion warning threshold, and select an item to see projected stock, its estimated depletion date, and a suggested reorder quantity when available (`GET /api/v1/analysis/forecast`).
  5. Open **Anomalies** (`AnomaliesScreen`), select a period, and inspect why a purchase was flagged. Mark it valid or as an error with an optional note, then confirm it appears in review history (`GET /api/v1/analysis/anomalies`, `POST /api/v1/analysis/anomalies/{transactionId}/review`, and `GET /api/v1/analysis/anomalies/reviews`).
  6. Open **Supplier Comparison** (`SupplierComparisonScreen`), select an item and date range, then compare supplier unit costs and switch between daily and monthly price history (`GET /api/v1/analysis/suppliers`).
  7. Open **Export Report** (`ExportReportScreen`), choose a report, period, and PDF or CSV, then download and open the generated file (`GET /api/v1/analysis/export`).
- **Expected Result:** Charts and rankings reflect server-computed aggregates for the selected filters and the business's recorded stock transactions and expenses. Forecasts show projected stock based on usage, anomaly decisions persist in review history, and exports open in the selected format.

---

## Test-Driven Development (TDD) Evidence

TDD (writing failing unit/integration tests **before** production implementation) was practiced across core backend and frontend features. Below are verified **Red → Green** commit hash pairs from the Git history (56 total explicit `test → feat/fix` pairs across the repository):

### Selected Verified TDD Commit Pairs

| Feature Area | Date | Failing Test Commit (Red) | Implementation Commit (Green) | Description |
| :--- | :---: | :--- | :--- | :--- |
| **Password Reset (OTP & Tokens)** | 2026-10-25 | `507e05f` | `8a3ab26` | 6-digit OTP generator for password reset codes |
| | 2026-10-25 | `77804a8` | `87269ef` | Revoke prior access/refresh tokens via per-user token version |
| | 2026-10-25 | `83f9d8c` | `3eda3fb` | Issue hashed, time-limited reset codes with expiry/reuse/lockout |
| | 2026-10-25 | `b015c99` | `7b4fc8e` | Async password reset email delivery after transaction commit |
| | 2026-10-25 | `0e06101` | `f9a76d9` | `/api/v1/auth/password/forgot` & `/reset` endpoints + rate limiting |
| **Inventory & Stock Operations** | 2026-10-25 | `ff551b8` | `762427a` | `inventory_transactions` table & recording received stock |
| | 2026-10-25 | `815a26a` | `6ee022b` | `POST /api/inventory/items/{id}/receive` contract & RBAC |
| | 2026-10-25 | `4ec1515` | `036f898` | Stock removal deduction, reason/note, insufficient-stock guard |
| | 2026-10-25 | `30c1960` | `36fd1fd` | `POST /api/inventory/items/{id}/remove` contract & RBAC |
| | 2026-10-25 | `6b34bce` | `56a6551` | Stock count adjustment recording previous & new quantities |
| | 2026-10-25 | `17bfeac` | `c07a6ed` | Inventory history query (newest first, item/type filters) |
| | 2026-10-26 | `cebbb96` | `1377390` | Numeric SKU uniqueness per name+unit & whole-number quantities |
| | 2026-10-26 | `01538d3` | `e278434` | Opening stock transaction recorded on item creation |
| **Google Sign-In & Security** | 2026-11-22 | `8b53282` | `c917379` | Google ID token verification (signature, issuer, audience, expiry) |
| | 2026-11-22 | `099aab2` | `e110dd4` | Password-less Google-linked user persistence (`users.google_sub`) |
| | 2026-11-22 | `898d3e2` | `2cd614f` | Linking Google clears old password and revokes prior tokens |
| | 2026-11-22 | `e3fd4bf` | `8b6322e` | Refuse linking accounts whose email differs only by accent |
| | 2026-11-22 | `0de73ef` | `10ca334` | Verify Google ID token before starting DB transaction |
| | 2026-11-22 | `f62c8fb` | `34880bb` | Retry sign-in transaction once on concurrent first-sign-in race |
| | 2026-11-22 | `5d23513` | `e8a3e91` | Require configured `azp` when Google ID token has multiple audiences |
| | 2026-11-22 | `8ec93da` | `8db255d` | Connect/read timeouts for Google JWKS signing-key fetch |
| | 2026-11-22 | `5854a9d` | `d0cf094` | `registerUser` requires existing transaction (`Propagation.MANDATORY`) |
| | 2026-11-22 | `914ebda` | `2ca9569` | Restrict Google account linking to Gmail or Workspace (`hd`) emails |
| | 2026-11-22 | `d708fbb` | `b6e76cb` | Return 4xx `ErrorResponse` bodies for Spring MVC client errors |
| **Stock Consumption Analytics** | 2026-11-25 | `049d87c` | `adc2bc5` | Aggregate consumption queries over inventory removals |
| | 2026-11-25 | `8b8e2d7` | `3622d39` | Stock consumption report calculations (Story #40) |
| | 2026-11-25 | `7373770` | `26edd5d` | `GET /api/v1/analysis/consumption` manager-only endpoint |
| | 2026-11-25 | `1c79cb7` | `24308a1` | DB index on `inventory_transactions` (business, type, date) |
| **Frontend Analytics & Charts** | 2026-11-25 | `7371be1` | `dafff11` | Frontend consumption API client (`analysisService.ts`) |
| | 2026-11-25 | `4e737c5` | `b817ffd` | Consumption formatting & period helper utilities |
| | 2026-11-25 | `17699bc` | `17ac072` | Shared SVG `LineChart` component |
| | 2026-11-25 | `08acdc8` | `a16b0db` | `StockConsumptionScreen` UI & tests (Story #40) |

---

## Design Principles & Software Quality Metrics

### SOLID, Cohesion & Coupling in Practice

1. **Single Responsibility Principle (SRP):**
   - **Backend:** HTTP transport, business logic, and persistence are strictly separated across `controller`, `service`/`service.impl`, and `repository`. Cross-cutting security concerns are isolated into focused collaborators: `JwtService` (token signing/validation), `RateLimitFilter` (IP/path throttling), `OtpGenerator` (cryptographic OTP generation), `PasswordResetMailer` (async SMTP delivery), `GoogleIdTokenVerifier` (JWKS token validation), and `InventoryAlertNotifier` (stock-threshold alert emission).
   - **Frontend:** API transport (`services/apiClient.ts`, `services/*Service.ts`), pure formatting/validation (`utils/`), responsive layout logic (`hooks/useResponsive.ts`), global state (`context/`), and presentation (`components/`, `screens/`) are separated into dedicated modules.
2. **Open/Closed Principle (OCP):**
   - Adding a new authentication flow (`GoogleAuthService`) reused `AuthenticationService.issueTokens()` and `registerUser()` without modifying existing username/password login logic.
   - Charting primitives (`LineChart`, `BarChart`, `ChartCard`) and form controls (`SearchSelectField`, `Screen`, `Button`) accept typed props so new analytics screens extend behavior without altering shared components.
3. **Liskov Substitution Principle (LSP):**
   - Domain services (`InventoryServiceImpl`, `StockServiceImpl`, `ExpenseServiceImpl`, `AlertServiceImpl`, `EquipmentServiceImpl`, `ConsumptionAnalysisServiceImpl`, `ProcurementAnalysisServiceImpl`, `AuditReportServiceImpl`, `RoleServiceImpl`) honor their interface contracts cleanly with zero broken hierarchies (`DIT` / hierarchy smells = `0`).
4. **Interface Segregation Principle (ISP):**
   - Instead of a single monolithic `InventoryService` or `AuthService`, interfaces are segregated by client need: `InventoryService` (item CRUD), `StockService` (stock movements & history), `ConsumptionAnalysisService` (consumption analytics), `ProcurementAnalysisService` (spending analytics), `PasswordResetService`, and `GoogleAuthService`.
5. **Dependency Inversion Principle (DIP):**
   - Controllers depend on service interfaces (`InventoryService`, `ExpenseService`, `AlertService`, etc.) injected via constructors (`@RequiredArgsConstructor`), enabling fast isolated Mockito unit tests and `@WebMvcTest` slices.

### Quantitative Quality Metrics (DesigniteJava v2.9.1 — Backend `src/main/java`)

DesigniteJava analyzed **103 classes, 302 methods, 13 packages (2,495 LOC)**:

- **Lack of Cohesion of Methods (LCOM)** *(0.00 = maximally cohesive, 1.00 = no cohesion)*:
  - **Average LCOM (44 measured classes):** **`0.044`** (exceptionally high cohesion)
  - **Classes with LCOM `< 0.50`:** **42 / 44 (95.5%)**
  - **Only 2 classes with LCOM `>= 0.50`:**
    - `SecurityConfig` (`LCOM = 0.75`, `LOC = 25`) — expected for a Spring `@Configuration` class exposing independent `@Bean` definitions.
    - `InventoryController` (`LCOM = 0.60`, `LOC = 21`) — thin REST controller delegating endpoints to `InventoryService`.
- **Cyclic Dependencies:** **`0`** (both Java backend packages and TypeScript frontend module graph).
- **Long Methods (Backend):** **`0`** across all 302 methods.

| Key Backend Class | LCOM | WMC | LOC | Fan-In | Fan-Out | Notes |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| `ConsumptionAnalysisServiceImpl` | `0.00` | 35 | 165 | 0 | 5 | High cohesion; well-decomposed helper methods |
| `ProcurementAnalysisServiceImpl` | `0.00` | 24 | 106 | 0 | 3 | High cohesion, low coupling |
| `ExpenseServiceImpl` | `0.00` | 24 | 118 | 0 | 6 | High cohesion across expense categories |
| `StockServiceImpl` | `0.00` | 17 | 102 | 0 | 8 | Cohesive stock movement transactions |
| `GoogleAuthService` | `0.00` | 15 | 85 | 1 | 6 | Clean separation of verification & persistence |
| `InventoryAlertNotifier` | `0.00` | 14 | 72 | 2 | 4 | Focused SRP alert trigger |
| `AlertServiceImpl` | `0.00` | 13 | 91 | 0 | 8 | Per-user alert filtering & dismissal |
| `RoleServiceImpl` | `0.17` | 16 | 64 | 0 | 7 | High cohesion role audit & assignment |
| `SecurityConfig` | `0.75` | 4 | 25 | 0 | 3 | Spring `@Configuration` bean factory (expected) |
| `InventoryController` | `0.60` | 5 | 21 | 0 | 3 | Thin REST controller (expected) |

### Frontend Structural Metrics (`frontend/src` — 117 source files, 13,897 LOC)
- **Cyclic Module Dependencies (`npx madge --circular --extensions ts,tsx src`):** **`0`**
- **TypeScript Strict Check (`npx tsc --noEmit`):** **0 errors**
- **ESLint (`npm run lint`):** **0 errors / 0 warnings**
- **Automated Tests (`npm test -- --ci --watchAll=false`):** **40 / 40 Jest suites passed (267 / 267 tests)**
- **Copy/Paste Duplication (`npx jscpd src --ignore "**/__tests__/**" --min-lines 10 --min-tokens 50`):** **0.57%** (79 duplicated lines across 6 incidental TSX clones; **0.00%** in `.ts` files), down from 1.44% (199 lines, 11 clones)
- **Dead Code & Unused Exports (`npx knip`):** **0 unused runtime dependencies**, **0 unused exports**, **0 unused exported types** (down from 2 unused dependencies, 21 unused exports, and 16 unused exported types)

---

## Code Smell Analysis Reports

Code smells were evaluated across both codebases using general-purpose, reproducible static analysis tools:

- **Backend (Java):** Analyzed with **DesigniteJava v2.9.1** (`0` Cyclic Dependency, `0` God Component, `0` Hub-like Modularization, `0` Hierarchy smells, `0` Long Method, `0` Empty Catch Clause). Most detected Architecture (`Feature Concentration`) and Design (`Broken Modularization`, `Unnecessary Abstraction`, `Unutilized Abstraction`) instances are standard Spring Boot package-by-layer and JPA/Lombok structural patterns.
- **Frontend (TypeScript):** Analyzed with **`madge`** (circular dependencies), **`jscpd`** (copy/paste duplication), **`knip`** (dead code, unused exports, and unused dependencies), **`eslint`** (lint hygiene), and **`tsc --noEmit`** (strict typing). Actionable smells were refactored by extracting shared modules (`PickerModal`, `AnalysisPeriodControls`, `jsonValidation`), uninstalling unused runtime dependencies (`@react-native/new-app-screen`, `base-64`), removing dead code and unused barrel re-exports, tightening module-private exports, and resolving shadowed-variable and inline-style lint warnings.

### Retained Frontend Smells & False Positives (With Rationale)

The following remaining tool findings were intentionally left unrefactored after review:

#### `jscpd` — Retained Clones (6 clones, 79 lines / 0.57%)

| Tool | Files | Lines / Scope | Classification | Rationale for Leaving Unrefactored |
| :--- | :--- | :--- | :--- | :--- |
| `jscpd` | `AdjustStock.tsx` ↔ `RemoveStock.tsx` | 12 lines (imports) | False positive / Incidental | Both screens import the same shared form primitives (`Screen`, `Button`, `TextField`, etc.); import lists cannot be meaningfully deduplicated. |
| `jscpd` | `AdjustStock.tsx` ↔ `RemoveStock.tsx` | 13 lines (submit `try/catch/finally`) | Intentional / Avoid over-abstraction | Standard form submission error-handling boilerplate for two distinct stock-movement workflows (`adjust` vs. `remove`); wrapping in a generic helper would obscure screen-specific validation and navigation. |
| `jscpd` | `LoginScreen.tsx` ↔ `SignUpScreen.tsx` | 13 lines (imports) | False positive / Incidental | Shared component imports across sibling auth screens; no duplicated business logic. |
| `jscpd` | `AddInventoryExpenseScreen.tsx` ↔ `AddMaintenanceExpenseScreen.tsx` | 14 lines (submit guard) | Intentional / Avoid over-abstraction | Parallel early-return validation guards for two distinct expense forms with different API payloads and validation rules; keeping each handler self-contained avoids tight coupling between unrelated forms. |
| `jscpd` | `ProcurementSpendingScreen.tsx` ↔ `StockConsumptionScreen.tsx` | 14 lines (`<PeriodRangePicker>` props) | False positive / Incidental | Both screens invoke the shared `PeriodRangePicker` component with matching prop names; this is normal JSX prop forwarding rather than duplicated implementation. |
| `jscpd` | `ProcurementSpendingScreen.tsx` ↔ `StockConsumptionScreen.tsx` | 13 lines (`row` `StyleSheet` block) | Intentional / Styling clarity | Parallel list-row styling using shared theme tokens across two analytics screens with different row layouts; forcing a shared row stylesheet would couple independent screen styles. |

#### `knip` — Retained False Positives (6 items)

| Tool | Finding | Location | Classification | Rationale for Leaving Unrefactored |
| :--- | :--- | :--- | :--- | :--- |
| `knip` | Unused file | `frontend/scripts/eslint-gitlab-codequality.js` | False positive (CI-invoked) | Invoked directly by `.gitlab-ci.yml` (`npx eslint . --format ./scripts/eslint-gitlab-codequality.js`) to generate GitLab Code Quality reports; `knip` does not trace CI scripts. |
| `knip` | Unused `devDependencies` (3) | `@babel/preset-env`, `@babel/runtime`, `react-native-dotenv` in `frontend/package.json` | False positive (Toolchain) | Required by the React Native / Babel / Metro build pipeline (`babel.config.js` conditionally loads `react-native-dotenv` when `NODE_ENV !== 'test'`). |
| `knip` | Unlisted dependency (2) | `@env` in `authService.ts` and `googleSignIn.ts` | False positive (Virtual module) | `@env` is a virtual module injected at compile time by `react-native-dotenv` (and mocked in `jest.setup.js` for unit tests), not an npm package. |

---

## AI Usage Disclosure

Portions of this project were developed with the assistance of generative AI coding tools, including **Google Antigravity (Gemini)**, **Claude Code**, and **ChatGPT Codex**.

- **Scope of Assistance:** Across the project lifecycle, AI tools were used to assist with feature implementation and debugging, UI refactoring, shared component extraction and code smell remediation (`jscpd`, `knip`, `eslint`, `DesigniteJava`), unit test scaffolding, rebase conflict resolution, and documentation drafting.
- **Attribution Note:** Per-commit `Co-Authored-By:` trailers and merge request disclosure notes were used inconsistently through development. Because of this, this section serves as the project-wide disclosure covering all AI-assisted contributions in the repository.
- **Human Review & Verification:** All architectural decisions, requirements alignment, code reviews, and merge approvals were conducted by the project authors. All AI-assisted changes were reviewed by team members, verified against automated test and lint suites (Maven/JUnit, Jest, ESLint, TypeScript), and tested locally / on Android emulators prior to merging. The authors take full responsibility for all code and documentation in this repository.
