# BizFlow — Mobile Application for Business Management

BizFlow is a full-stack mobile business management platform built for CSCI 5308 (Group 05). It combines a **Spring Boot 4 (Java 21) REST API** backed by **MySQL 8 / MariaDB & Liquibase** with a **React Native (TypeScript)** mobile client supporting Android phones and tablet split-pane layouts.

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Documentation & Setup Guides](#documentation--setup-guides)
  - [Dependencies Summary](#dependencies-summary)
  - [Quick Start & Deployment](#quick-start--deployment)
- [Usage Scenarios](#usage-scenarios)
- [CI/CD Pipeline](#cicd-pipeline)
- [Test-Driven Development (TDD) Evidence](#test-driven-development-tdd-evidence)
- [Design Principles & Software Quality Metrics](#design-principles--software-quality-metrics)
- [Code Smell Analysis Reports](#code-smell-analysis-reports)
- [Clean Code Practices](#clean-code-practices)
- [AI Usage Disclosure](#ai-usage-disclosure)

---

## Architecture Overview

```text
group05/
├── backend/                 # Spring Boot 4.1.1 (Java 21), MySQL 8 / MariaDB, Liquibase, OpenAPI/Swagger
│   ├── src/main/java/com/bizflow/bizflow/
│   │   ├── config/          # Security, JWT, RateLimitFilter, GoogleAuthConfig, OpenAPI
│   │   ├── controller/      # 18 REST controllers (/api/v1/* and /api/inventory/*)
│   │   ├── service/         # Feature-scoped services (analytics, audit, authentication, expense, inventory, passwordreset)
│   │   ├── equipment/       # Equipment service & domain logic
│   │   ├── repository/      # Spring Data JPA & JDBC repositories
│   │   ├── entity/          # JPA entities & auth models
│   │   ├── dto/             # Immutable Java record request/response DTOs
│   │   └── exception/       # Custom exceptions & @RestControllerAdvice handlers
│   ├── src/test/            # JUnit unit, MVC and database integration tests
│   ├── Dockerfile           # Java 21 runtime image for the built backend JAR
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
│   ├── android/             # Gradle wrapper and Android application build
│   ├── .env.example         # API and Google Sign-In configuration template
│   └── README.md            # Frontend dependencies, .env setup, Metro/Android run, lint/tests & API notes
├── docs/code-quality/backend/ # DesigniteJava architecture, design, and implementation smell CSVs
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
| **Frontend** | Node.js `>= 22.13` & npm, Watchman *(macOS)*, Android Studio, JDK 21, Android SDK Platform 37, Build Tools 37.0.0 and NDK 27.1.12297006 | [frontend/README.md — Prerequisites](frontend/README.md#1-prerequisites--installation) |

### Quick Start & Deployment

1. **Clone the repository:**
   ```bash
   git clone https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05.git
   cd group05
   ```
2. **Start the Backend API (`http://localhost:9090`):** Follow [backend/README.md](backend/README.md#running-the-application) to configure database credentials and the JWT signing key, then run `./mvnw spring-boot:run`.
3. **Start the Android Frontend:** Follow [frontend/README.md](frontend/README.md#running-the-application) to copy `frontend/.env.example` to `frontend/.env`, run `npm ci`, start Metro (`npm start`), and launch Android (`npm run android`).
4. **Run Automated Tests:** See [backend/README.md — Running Tests](backend/README.md#running-tests) and [frontend/README.md — Testing, Linting & Type Checking](frontend/README.md#testing-linting--type-checking).
5. **Deploy Backend to the Dalhousie VM (`dev` `:9091` / `prod` `:9090`):** Follow [backend/README.md — Deploying with Docker Compose](backend/README.md#deploying-with-docker-compose) using `./deploy.sh [dev|prod]`. For a mobile APK that runs without Metro, see [Build and install a standalone Android APK](frontend/README.md#5-build-and-install-a-standalone-android-apk).

---

## Usage Scenarios

*Note: Each registered user account is mapped 1:1 to its own business workspace (multi-user RBAC administration was deferred from the current release scope).*

After starting the API and Android app, use a fresh test account and run the scenarios in order. For the inventory and expense flows, create a `Baking` category, a `Flour` item with SKU `1`, unit `kg`, opening quantity `10`, and minimum level `3`, and an `Oven` equipment record. Use transaction dates in the period selected for analytics. Use a disposable report for the audit deletion scenario.

### Scenario 1: Business Owner Sign-Up, Login, Google Sign-In, Password Reset & Account Profile
- **Actor:** Business Owner
- **Preconditions:** Backend API and MySQL/MariaDB are running; Mailpit (or SMTP) is running for password reset emails.
- **Steps:**
  1. Open BizFlow and tap **Sign Up**. Enter your first name, last name, email, password, and password confirmation, then submit. BizFlow creates the workspace during registration.
  2. Verify automatic sign-in and navigation to the **Home Dashboard** (`HomeScreen`), where module cards (Inventory, Expenses, Equipment, Audit, Analysis) are displayed.
  3. Open **Profile** (`ProfileScreen`) to view account/business information and **Settings** (`SettingsScreen`) to access notification history or sign out. After signing out, sign in again with the same email and password to verify access to the same workspace.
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
     - **Remove Stock** (`POST /api/inventory/items/{id}/remove`) — deducts quantity with a removal reason (`USED`, `WASTED`, or `SOLD`) and optional note; rejects removals exceeding available stock.
     - **Adjust Stock** (`POST /api/inventory/items/{id}/adjust`) — reconciles physical count with a reason, recording previous and new quantities.
  4. Open **Categories** from Inventory or tap **+ Add category** on the item form. Create a category, then return to the form and select it. Try a duplicate name to verify validation.
  5. Open **Inventory History** (`InventoryHistory`) and filter transactions by item or transaction type (`GET /api/inventory/transactions`).
- **Expected Result:** Search/filter, item edits, and stock movements work atomically; invalid/negative inputs are rejected; and all transactions appear newest-first with SKU, unit, timestamp, and recording user.

### Scenario 3: Equipment & Multi-Category Expense Tracking
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Equipment** (`EquipmentScreen`), add a new piece of equipment (name, company, cost), and verify it persists (`POST /api/v1/equipment` & `GET /api/v1/equipment`).
  2. From **Home**, open **Expenses** (`ExpensesScreen`) and switch between **Inventory**, **Maintenance**, and **Other** tabs:
     - **Add Inventory Expense:** Select an inventory item (read-only current quantity fetched from API), enter unit cost and purchase date, preview the calculated total, and save (`POST /api/v1/expenses/inventory`).
     - **Add Maintenance Expense:** Select the equipment created in Step 1, enter repair date, amount, and description, and save (`POST /api/v1/expenses/maintenance`).
     - **Add Other Expense:** Enter custom expense details and save (`POST /api/v1/expenses/others`).
  3. Tap any existing expense to open **Edit Expense** (`EditExpenseScreen`), modify fields, and save (`PUT /api/v1/expenses/{category}/{id}`).
  4. Filter inventory expenses by month (`YYYY-MM`) and open **History**, and check the category and month totals against the saved expenses.
- **Expected Result:** All expense categories persist scoped to the user's business, failed saves preserve form inputs with error feedback, and totals match server-side calculations.

### Scenario 4: Real-Time Low-Stock / Out-of-Stock Alerts & Notification History
- **Actor:** Business Owner
- **Steps:**
  1. Start with Flour above its minimum level of 3. Remove or adjust stock to 3 and verify a low-stock alert. Then reduce the quantity to 0 and verify an out-of-stock alert.
  2. Return to **Home** and observe the pulsating bell icon with an unread badge count in `HomeHeader`.
  3. Tap the bell icon to open the **Alerts Panel** (`AlertsPanel`), distinguishing **New** vs. **Earlier** alerts; dismiss an alert and verify dismissal persists.
  4. Use **Mark all read** and confirm the unread count clears.
  5. Navigate to **Settings → Notification History** (`NotificationHistoryScreen`) and filter historical alerts by date range and product type (`GET /api/v1/alerts`).
- **Expected Result:** `InventoryAlertNotifier` automatically emits low-stock / out-of-stock alerts on stock changes, and read/dismiss states persist cleanly for the business account.

### Scenario 5: Audit Reports (PDF Upload, Manual Entry, Viewing & Deletion)
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Audit** (`AuditScreen`), which loads saved business audit reports (`GET /api/v1/audit/reports`).
  2. Tap **Upload PDF** (`AuditUploadScreen`), select a PDF report from the device, and upload it (`POST /api/v1/audit/reports/pdf`), where Apache PDFBox validates and extracts report metadata server-side.
  3. Alternatively, use **Manual Entry** (`AuditManualEntryScreen`) to enter a report title, audit date, and auditor. Add optional findings and an amount, then tap **Save report** (`POST /api/v1/audit/reports/manual`).
  4. Select any saved report from the list to inspect its details in `AuditReportDetailsScreen`.
  5. Open a disposable report, tap **Delete report**, and confirm. Return to the list and verify it is gone (`DELETE /api/v1/audit/reports/{id}`).
- **Expected Result:** Uploaded PDF reports are validated, parsed, persisted in the database, and listed across sessions alongside report details.

### Scenario 6: Business Analytics
- **Actor:** Business Owner
- **Steps:**
  1. From **Home**, open **Analysis** (`AnalysisScreen`). For meaningful report results, record receipts for Flour from two named suppliers at different costs and make a few stock removals within the selected date range.
  2. Open **Stock Consumption** (`StockConsumptionScreen`), select a date range and group by day, week, or month. Search the turnover ranking and select an item to inspect its interactive `LineChart` (`GET /api/v1/analysis/consumption` and `GET /api/v1/analysis/consumption/items`).
  3. Open **Procurement Spending** (`ProcurementSpendingScreen`), choose a date range, and inspect total spend and `BarChart` breakdowns by supplier and category (`GET /api/v1/analysis/procurement`).
  4. Open **Forecasting** (`ForecastScreen`), choose the depletion warning threshold, and select an item to see projected stock, its estimated depletion date, and a suggested reorder quantity when available (`GET /api/v1/analysis/forecast`).
  5. Open **Anomalies** (`AnomaliesScreen`), select a period, and inspect why a purchase was flagged. Mark it valid or as an error with an optional note, then confirm it appears in review history (`GET /api/v1/analysis/anomalies`, `POST /api/v1/analysis/anomalies/{transactionId}/review`, and `GET /api/v1/analysis/anomalies/reviews`).
  6. Open **Supplier Comparison** (`SupplierComparisonScreen`), select an item and date range, then compare supplier unit costs and switch between daily and monthly price history (`GET /api/v1/analysis/suppliers`).
  7. Open **Export Report** (`ExportReportScreen`), choose a report, period, and PDF or CSV, then download and open the generated file (`GET /api/v1/analysis/export`).
- **Expected Result:** Charts and rankings reflect server-computed aggregates for the selected filters and the business's recorded stock transactions and expenses. Forecasts show projected stock based on usage, anomaly decisions persist in review history, and exports open in the selected format.

---

## CI/CD Pipeline

BizFlow uses GitLab CI to build the backend, run automated tests, and publish frontend code quality findings. The frontend job can run independently of the backend job. [Pipeline configuration](.gitlab-ci.yml)

| Rubric criterion | Job | What GitLab runs | Evidence in GitLab |
| --- | --- | --- | --- |
| Build | `backend-pipeline` | Maven runs `clean verify` on Java 21, compiling the backend and packaging the Spring Boot JAR. | Download the JAR from the backend job artifacts. |
| Test | `backend-pipeline` | Maven runs the backend tests, with a MySQL 8.4 service available for Spring Boot integration tests and Liquibase migrations. | GitLab imports the Maven JUnit XML reports into the pipeline test results. |
| Test | `frontend-pipeline` | Node 22 installs dependencies from the lockfile with `npm ci`. The job runs ESLint, TypeScript checks, and Jest in CI mode. | The frontend job log shows the Jest suite and test results. |
| Code quality | `frontend-pipeline` | ESLint writes `gl-code-quality-report.json` through the project formatter. A separate lint command enforces lint errors. | GitLab imports the report as a `codequality` artifact and displays findings in merge requests. |

The jobs run for relevant changes in merge requests and on `main` or `development`. To run both on the same revision, start a pipeline from the GitLab web UI, then open the job logs and reports. The Android APK is built with Gradle using the [frontend build guide](frontend/README.md#5-build-and-install-a-standalone-android-apk).

The pipeline publishes ESLint findings through GitLab's direct Code Quality integration. GitLab's built-in CodeClimate template is a separate, deprecated integration. [GitLab Code Quality documentation](https://docs.gitlab.com/ci/testing/code_quality/)

Deployment to the Dalhousie VM is operator-triggered. The deployment script packages and uploads the backend JAR over SSH and starts the chosen Compose service. [Backend deployment guide](backend/README.md#deploying-with-docker-compose)

---

## Test-Driven Development (TDD) Evidence

### Test coverage

| Suite | Line coverage | Branch coverage | Test result | Measurement scope |
| --- | ---: | ---: | --- | --- |
| Backend (JaCoCo) | **95.63%** (2,210 / 2,311) | 81.68% (780 / 955) | 631 passed | Production Java under `backend/src/main/java` |
| Frontend (Jest) | **88.17%** (2,058 / 2,334) | **81.14%** (1,708 / 2,105) | 356 passed across 51 suites | Application source scoped by [`collectCoverageFrom`](frontend/jest.config.js) |

Both local runs exceed the rubric's 75% line-coverage threshold.

#### Run the coverage reports

**Backend**

Configure the test database, then run the following from `backend/`. [Backend test setup](backend/README.md#running-tests)

```bash
./mvnw clean org.jacoco:jacoco-maven-plugin:0.8.16:prepare-agent \
  verify org.jacoco:jacoco-maven-plugin:0.8.16:report
```

Open `backend/target/site/jacoco/index.html` to view the report.

**Frontend**

Install the frontend dependencies, then run the following from `frontend/`. [Frontend test setup](frontend/README.md#testing-linting--type-checking)

```bash
npm test -- --runInBand --coverage --coverageReporters=text-summary
```

### Integration tests

The table lists the backend Spring Boot integration suites, application context smoke test, MVC security slices, and transaction proxy test.

| Suite | What it exercises |
| --- | --- |
| [`BizflowApplicationTests`](backend/src/test/java/com/bizflow/bizflow/BizflowApplicationTests.java) | Spring Boot application context startup and wiring. |
| [`GoogleSignInFlowIntegrationTest`](backend/src/test/java/com/bizflow/bizflow/GoogleSignInFlowIntegrationTest.java) | HTTP and security wiring, Google token exchange, and account persistence. |
| [`GoogleSignInRateLimitIntegrationTest`](backend/src/test/java/com/bizflow/bizflow/GoogleSignInRateLimitIntegrationTest.java) | Rate limiting through the Google sign-in HTTP endpoint. |
| [`GoogleAccountPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/authentication/GoogleAccountPersistenceTest.java) | Passwordless account persistence, account linking, token revocation, and retries through transaction proxies. |
| [`AuthenticationServiceTransactionTest`](backend/src/test/java/com/bizflow/bizflow/service/authentication/AuthenticationServiceTransactionTest.java) | Spring transaction proxy enforcement for user registration. |
| [`PasswordResetSecurityTest`](backend/src/test/java/com/bizflow/bizflow/config/PasswordResetSecurityTest.java) | Spring MVC security configuration for password-reset routes. |
| [`SecurityAuthorizationTest`](backend/src/test/java/com/bizflow/bizflow/config/SecurityAuthorizationTest.java) | Spring MVC authorization rules for protected endpoints. |
| [`InventoryPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/InventoryPersistenceTest.java) | Numeric SKU and pack-size handling and database uniqueness constraints. |
| [`StockPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/StockPersistenceTest.java) | Stock movements, persisted quantities and transaction history, and business isolation. |
| [`AlertPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/repository/AlertPersistenceTest.java) | Per-user read state, unread counts, business isolation, and alert filters. |
| [`EquipmentPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/equipment/EquipmentPersistenceTest.java) | Equipment creator persistence and business-scoped listing. |
| [`ExpenseMonthPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/ExpenseMonthPersistenceTest.java) | Monthly expense filtering and business isolation. |
| [`AuditReportPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/AuditReportPersistenceTest.java) | PDF parsing and storage, manual report creation, and business-scoped listing and deletion. |
| [`ConsumptionQueryPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/repository/ConsumptionQueryPersistenceTest.java) | Consumption aggregation, date bounds, item filters, business isolation, and the stock transaction index. |
| [`InventoryForecastPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/InventoryForecastPersistenceTest.java) | Forecasting from persisted consumption and recalculation after stock changes. |
| [`ProcurementAnalysisPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/ProcurementAnalysisPersistenceTest.java) | Business-scoped spending by supplier and category backed by stock receipts. |
| [`ProcurementAnomalyPersistenceTest`](backend/src/test/java/com/bizflow/bizflow/service/ProcurementAnomalyPersistenceTest.java) | Detection from persisted purchases, review history, and rejection of unknown purchases. |

### Test best practices

- **Control time explicitly.** Password-reset tests inject a fixed Java `Clock` for expiry and lockout checks. Notification history tests set and restore Jest fake timers for date-sensitive filters. [Password reset tests](backend/src/test/java/com/bizflow/bizflow/service/passwordreset/PasswordResetServiceTest.java), [notification history tests](frontend/src/screens/settings/__tests__/NotificationHistoryScreen.test.tsx)

| Feature | Practice demonstrated |
| --- | --- |
| **Inventory** | Parameterized receipt, removal, and adjustment tests share assertions across invalid inputs and verify that rejected requests leave stock unchanged by never calling the stock service. [Stock controller tests](backend/src/test/java/com/bizflow/bizflow/controller/StockControllerTest.java) |
| **Expenses** | A parameterized MVC test checks zero and negative amounts against the same validation contract and verifies that rejected requests never reach the expense services. [Expense controller tests](backend/src/test/java/com/bizflow/bizflow/controller/ExpenseControllerTest.java) |
| **Analytics** | Consumption report tests inject a fixed clock and exercise ranges ending today, ending in the future, or exceeding 366 days. The results are independent of the day the tests run. [Consumption analysis tests](backend/src/test/java/com/bizflow/bizflow/service/analytics/ConsumptionAnalysisServiceTest.java) |
| **Audit** | The upload test uses a real PDF and checks that the original bytes are preserved. Separate cases cover empty, mislabeled, and pageless files using a shared rejection assertion. [Audit report service tests](backend/src/test/java/com/bizflow/bizflow/service/audit/AuditReportServiceTest.java) |

### Test and implementation commits

| Feature area | Test commit | Implementation or refactor commit | Behavior covered |
| --- | --- | --- | --- |
| Password Reset (OTP & Tokens) | [`507e05f`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/507e05fb0ec49ce1cd7f4b7a8e505e84a35603c3) | [`8a3ab26`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8a3ab260a1d8fbb534aaf828cfc3661b7868be30) | 6-digit OTP generator for password reset codes |
| Password Reset (OTP & Tokens) | [`77804a8`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/77804a8b08a7dce08e8701150e91a76ac87a2e55) | [`87269ef`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/87269ef22b8afa822a1083a85f15642c087e2513) | Revoke prior access/refresh tokens via per-user token version |
| Password Reset (OTP & Tokens) | [`83f9d8c`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/83f9d8c352a9e4d1f7cae84892b2f4cfcc939d07) | [`3eda3fb`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/3eda3fb6e4a09418404137d41533e512e34e5736) | Issue hashed, time-limited reset codes with expiry/reuse/lockout |
| Password Reset (OTP & Tokens) | [`b015c99`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b015c99074a819046cc5c061569df8424b5f1f98) | [`7b4fc8e`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/7b4fc8e484ee61b83324d8978c7d325b4bd2274c) | Async password reset email delivery after transaction commit |
| Password Reset (OTP & Tokens) | [`0e06101`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/0e06101359544bd8055a7974c858963ccf08eae4) | [`f9a76d9`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/f9a76d9d1b575b95da1171b724f9dcbe0a396c4f) | `/api/v1/auth/password/forgot` & `/reset` endpoints + rate limiting |
| Inventory & Stock Operations | [`ff551b8`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ff551b80bfe28cfdd2cbf25bbfa18fe49c10346c) | [`762427a`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/762427a60db5d9f1b5a60718f30dd76c66a11c4c) | `inventory_transactions` table & recording received stock |
| Inventory & Stock Operations | [`815a26a`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/815a26aa5c77b7432f367ff8b208f26e166fee0e) | [`6ee022b`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/6ee022b6bcab21b9bb0969e170727ec83d93a263) | `POST /api/inventory/items/{id}/receive` contract & RBAC |
| Inventory & Stock Operations | [`4ec1515`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/4ec151585bc11f034cb839c4e6a576760b314728) | [`036f898`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/036f898f61e3dbc5ca57697ef1b64451292ba8b2) | Stock removal deduction, reason/note, insufficient-stock guard |
| Inventory & Stock Operations | [`30c1960`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/30c1960e910cf82afa495d6103e3cedd2dc209b2) | [`36fd1fd`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/36fd1fd8b6a050337e0f4fa7d4c501110b52c665) | `POST /api/inventory/items/{id}/remove` contract & RBAC |
| Inventory & Stock Operations | [`6b34bce`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/6b34bcef39532657a6929ae2c603071c1d013ce6) | [`56a6551`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/56a6551bca8abc44e167b5f55ba8cb3d3f96c7fe) | Stock count adjustment recording previous & new quantities |
| Inventory & Stock Operations | [`17bfeac`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/17bfeacf97d2d59d99747ef7784d472c1548c560) | [`c07a6ed`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/c07a6edb237d5b7df60a7ae8cd27d3bb6fd263c6) | Inventory history query (newest first, item/type filters) |
| Inventory & Stock Operations | [`cebbb96`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/cebbb96cb4e12ac4dc92192030b5cc8a7b3b70a9) | [`1377390`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/137739001d2f3b1dd4d7b04a5f13f8a0a0dc7a00) | Numeric SKU uniqueness per name+unit & whole-number quantities |
| Inventory & Stock Operations | [`01538d3`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/01538d3f065570112c566316f56bbf54157e249c) | [`e278434`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e278434abae625add43e03481a5b5565d066737d) | Opening stock transaction recorded on item creation |
| Inventory & Stock Operations | [`b9a3eca`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b9a3ecaadde79b80d3d778a73b9a0e9ed3dfdd75) | [`98637f0`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/98637f095d04935ced53d8b7ca04cc4194eff4c5) | Adjust-stock HTTP contract, validation, and role access |
| Inventory & Stock Operations | [`1c6cbdc`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/1c6cbdc36c431e2e2fad38e9e424c7d5bebf48c3) | [`b010344`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b010344a401548a7fa7fc80d2d9a7ba0a7b2ffb1) | Stock history HTTP contract and role access |
| Inventory & Stock Operations | [`f4bea21`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/f4bea21d99a5a0914d12dfec066345dcbe719cb9) | [`9b958bb`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/9b958bb8ca8cb3305ce3a7122dca9e60a8a4c466) | Reject fractional stock removals |
| Inventory & Stock Operations | [`9bb06f9`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/9bb06f925e24c8e67e1c7d269c9d07593df06a33) | [`ef7c6ed`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ef7c6ed5d549ce0f2e7b9cd88f8c30ff766a61f2) | Reject fractional counted quantities |
| Inventory & Stock Operations | [`76a53ea`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/76a53ea48fd442192d8cc7a63e84e81b96068a47) | [`a091e61`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/a091e61e299a81cb9be8b7ebf88f9dc7f80f346f) | Include pack size and unit in stock history |
| Google Sign-In & Security | [`8b53282`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8b532823ac7695e8cea1f08a835d64c350e0471b) | [`c917379`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/c917379de78263928830f2aabb50ec24b268112f) | Google ID token verification (signature, issuer, audience, expiry) |
| Google Sign-In & Security | [`099aab2`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/099aab292d265f22a028fac3f72a7b8c97d533ee) | [`e110dd4`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e110dd4fb3877af22be7c68d2e1a621819899dbf) | Password-less Google-linked user persistence (`users.google_sub`) |
| Google Sign-In & Security | [`898d3e2`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/898d3e2a42d6a33b8c77b01320e86ab5df915734) | [`2cd614f`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/2cd614f88a8cbfdb3904ca8817d5c8302df6851f) | Linking Google clears old password and revokes prior tokens |
| Google Sign-In & Security | [`e3fd4bf`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e3fd4bf4c37ffd8cc5284681eb50d3ffb9cb6c66) | [`8b6322e`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8b6322eb2a698f5e636183436136e144d2e12aa2) | Refuse linking accounts whose email differs only by accent |
| Google Sign-In & Security | [`0de73ef`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/0de73ef8a7c14f3a4c9da6eec85498874c8d2238) | [`10ca334`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/10ca334acf7869a7d9812fc7f55a591d073e15e3) | Verify Google ID token before starting DB transaction |
| Google Sign-In & Security | [`f62c8fb`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/f62c8fb4335e715f5a975c900f39d253257d5320) | [`34880bb`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/34880bbc52f25ae7d22c173c1b5d7021eb8984b7) | Retry sign-in transaction once on concurrent first-sign-in race |
| Google Sign-In & Security | [`5d23513`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/5d23513757f330dcec6ef854fe356fd66d31e271) | [`e8a3e91`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e8a3e91324d1b37ce87e464ed81e97b0f7e6ff97) | Require configured `azp` when Google ID token has multiple audiences |
| Google Sign-In & Security | [`8ec93da`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8ec93dac72cecfc87bd58898fb51ee4ed50a1fa0) | [`8db255d`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8db255ddb2bdffb0243eff360585ac85322e08b1) | Connect/read timeouts for Google JWKS signing-key fetch |
| Google Sign-In & Security | [`5854a9d`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/5854a9dae1f66762946b69aec8840cbc20425f27) | [`d0cf094`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/d0cf094c1562cd64389aa5d02367cbc6cb98acae) | `registerUser` requires existing transaction (`Propagation.MANDATORY`) |
| Google Sign-In & Security | [`914ebda`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/914ebda955d2f1ad5b41d4b3942596868419d3f4) | [`2ca9569`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/2ca9569f1dc1a774bf192e382a58292e6b6ca935) | Restrict Google account linking to Gmail or Workspace (`hd`) emails |
| Google Sign-In & Security | [`d708fbb`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/d708fbb47e788e2aeb82e97310eb7e4217ea9509) | [`b6e76cb`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b6e76cb8d7ed304c18b865d81188379d3e097079) | Return 4xx `ErrorResponse` bodies for Spring MVC client errors |
| Google Sign-In & Security | [`a68b15b`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/a68b15b9736101e611cef3845ab25fbf26615bd4) | [`02c94e8`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/02c94e85eac1c8485aaa67b1584a3a25cfd6fd87) | Refuse password login for accounts without passwords |
| Google Sign-In & Security | [`8e33547`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8e335479af8cc89f0fa3a8d392fdc6f32da88ffc) | [`8d73850`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8d73850d3a6730bae01270201fe6acff24c3f3ec) | Sign-in for linked accounts and rejection for disabled or locked accounts |
| Google Sign-In & Security | [`da1f993`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/da1f993df77def2a8b582d528e2bc07ebd230679) | [`0b98f66`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/0b98f66cbd02be50a5f6aa0fae664f232f717516) | Link a Google identity to the existing account |
| Google Sign-In & Security | [`45202a4`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/45202a48faa6ca098a66c4e14d109cef1a5ed56e) | [`dd0117d`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/dd0117d8d5e5f97ad733e0dba4b13e62317b03ff) | Register a password-less account at first Google sign-in |
| Google Sign-In & Security | [`c3c6a00`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/c3c6a0084aa996a8744648181a76cec44ed924e1) | [`66f91cd`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/66f91cd74413dbbedc812b51283d34cf72b353ae) | Google sign-in HTTP endpoint and token response |
| Google Sign-In & Security | [`f7c0f6f`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/f7c0f6f1b4d7cc86f8558931b30e9576fc16e4a1) | [`e92365a`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e92365ad88e63040a87298f0eaa60ceedac6bb58) | Allow the Google sign-in endpoint before authentication |
| Google Sign-In & Security | [`3030227`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/3030227cc9c48aeae1a989257219d64c7afc6a26) | [`a4ed387`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/a4ed3872e7578727bb7c9609e0da28557de5bda1) | Keep the Google decoder out of bearer-token bean discovery |
| Google Sign-In & Security | [`313b205`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/313b205feb91b941bdd2ce641e13bc435758ce41) | [`4c8e0ce`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/4c8e0ce281b7cba8dc705bf24276c9a69895865d) | Issue BizFlow tokens for an already-authenticated user |
| Google Sign-In & Security | [`bccf5f6`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/bccf5f6f5d343e504a8242eb2e5765f01476304d) | [`4f4fa11`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/4f4fa112156478c09f7230cdeeb45ed9c2a5fb8b) | Register a new user with their business, staff record, and default role |
| Stock Consumption Analytics | [`049d87c`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/049d87cbde715b87f6cc60fded7de1be197f75e5) | [`adc2bc5`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/adc2bc5770b1059a9db072b20eb6a6a935a5561f) | Aggregate consumption queries over inventory removals |
| Stock Consumption Analytics | [`8b8e2d7`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/8b8e2d7ca507d16bdec8ef11a05d121b23277e5a) | [`3622d39`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/3622d39b9ec8c732e2632d4a5cb03eeb30648fd3) | Stock consumption report calculations (Story #40) |
| Stock Consumption Analytics | [`7373770`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/73737707466d786d081ee8f786ec210881d14ea1) | [`26edd5d`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/26edd5d43da7f74d2fd0f424c0bdd12d9bac23d4) | `GET /api/v1/analysis/consumption` manager-only endpoint |
| Stock Consumption Analytics | [`1c79cb7`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/1c79cb76f56500a618700d5e90cbf8fc33791cb3) | [`24308a1`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/24308a1e9d4d93988dfd778264acf53a66af60e3) | DB index on `inventory_transactions` (business, type, date) |
| Frontend Analytics & Charts | [`7371be1`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/7371be1dd2dff95957452f20cf5925a7fc2e9aae) | [`dafff11`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/dafff1100630446df590ff86c5c77e7fc68a8287) | Frontend consumption API client (`analysisService.ts`) |
| Frontend Analytics & Charts | [`4e737c5`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/4e737c528bc710ac68625e58fc058c3e6a553d19) | [`b817ffd`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b817ffd6c96757144f82a5809ef9f5b696eff800) | Consumption formatting & period helper utilities |
| Frontend Analytics & Charts | [`17699bc`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/17699bc09cf8e388c1aac9bdaaf217376f36d7f8) | [`17ac072`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/17ac072c98999d20017cf3f2f763ea3da5bb4d8a) | Shared SVG `LineChart` component |
| Frontend Analytics & Charts | [`08acdc8`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/08acdc8aba293e58bf9d660e1bb14eee86b6dbfe) | [`a16b0db`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/a16b0db01336e448fbcb8ef9c1ab5d957d0a4371) | `StockConsumptionScreen` UI & tests (Story #40) |
| Expense overview and inventory expense entry | [`86a49ac`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/86a49ac9748c3091fe78d5d8e042822cc80082e6) | [`86a49ac`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/86a49ac9748c3091fe78d5d8e042822cc80082e6) | Tests for expense overview and inventory expense validation. |
| Maintenance and other expense screens | [`ec8389d`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ec8389da00ed59f55ff0a7fe36ab6b5158cdbf08) | [`ec8389d`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ec8389da00ed59f55ff0a7fe36ab6b5158cdbf08) | Screen tests for maintenance and other expense categories. |
| Expense and equipment API integration | [`713d656`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/713d65637511ae7c28e9227ce25cdf33b7afbbf6) | [`713d656`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/713d65637511ae7c28e9227ce25cdf33b7afbbf6) | Screen and API-client tests for expense and equipment workflows. |
| Initial audit screens | [`ab613b6`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ab613b60b51b70c645e5d9d5f7037326ccc19cd5) | [`ab613b6`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ab613b60b51b70c645e5d9d5f7037326ccc19cd5) | Navigation tests for audit screens. |
| Audit upload and listing backend | [`d00b7fd`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/d00b7fdcea47b972c2cb18483ee180b0589f528c) | [`d00b7fd`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/d00b7fdcea47b972c2cb18483ee180b0589f528c) | MySQL persistence tests for upload and report listing. |
| Connected audit screens | [`e9b074e`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e9b074ec6b10bf1b0ed9bfe4fbf5c8393bda200a) | [`e9b074e`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e9b074ec6b10bf1b0ed9bfe4fbf5c8393bda200a) | Screen and API-client tests for audit listing and uploads. |
| Procurement spending screen | [`61d7120`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/61d71202d55c041c992e8ad8a75c038e089410e0) | [`61d7120`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/61d71202d55c041c992e8ad8a75c038e089410e0) | Screen and date-range utility tests for procurement spending. |
| Procurement spending backend integration | [`5b4a142`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/5b4a142ee94e64c5a5750f5a20906d3803bf08ec) | [`5b4a142`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/5b4a142ee94e64c5a5750f5a20906d3803bf08ec) | Controller, persistence, and calculation tests for spending analytics. |
| Inventory forecast | [`b117d2c`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b117d2cac6c53b2f7eae0fe4610eab5409f93375) | [`b117d2c`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/b117d2cac6c53b2f7eae0fe4610eab5409f93375) | Tests for depletion dates and the forecast report. |
| Procurement anomaly detection | [`1c35a85`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/1c35a85d2e07100f9ec31078ce704c807a53f4ee) | [`1c35a85`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/1c35a85d2e07100f9ec31078ce704c807a53f4ee) | Tests for anomaly detection and review history. |
| Manual audit entry and PDF extraction | [`fdf8230`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/fdf82304183e0b784c220b527e77e5317b746303) | [`fdf8230`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/fdf82304183e0b784c220b527e77e5317b746303) | Tests for manual report creation, PDF field extraction, and report deletion. |
| Expense month filtering and maintenance | [`4476652`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/44766520e95cc762f91e3f7a2de1488c4c6669ab) | [`4476652`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/44766520e95cc762f91e3f7a2de1488c4c6669ab) | Tests for month filters and maintenance expense workflows. |
| Expense update API client | [`10e2bf1`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/10e2bf1ab934eab8d79dfce9b81f7d5cc029efca) | [`4fa1941`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/4fa1941c416ad8d2d0251e67b1763132c0e37119) | API tests for updates across all expense categories. |
| Supplier comparison backend | [`0f99a83`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/0f99a83961b728e164c192de57d199cb82cadc46) | [`aec31ac`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/aec31ac3a2b673f85b8439ff68177f4e2caf690a) | Supplier pricing and business isolation tests. |
| Supplier comparison frontend | [`bf88353`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/bf8835390312fe2dd615c7853ead7348e8e4faaa) | [`5f1fb9f`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/5f1fb9f3d8e08e572ba222a0f93314171ba67c9a) | Supplier API parsing and chart grouping tests. |
| Backend report export | [`9467d73`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/9467d739ac44bfd8d6deef2b34f02fe574eab24a) | [`6c8fe11`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/6c8fe116b74f8aac4dc741473a353c231a40e48f) | Report output, pagination, and date validation tests. |
| Frontend report export | [`52187a7`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/52187a7411f0567fa95d5c25b45f5a3cf8c4114b) | [`fdfc128`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/fdfc12888a85541923fa7012c20af790958d0ee6) | PDF and CSV download tests, including cancellation cleanup. |
| Audit creation and upload validation | [`e86f328`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/e86f32890b042b00b88c4a47291659f26927b63b) | [`fdf8230`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/fdf82304183e0b784c220b527e77e5317b746303) | Service tests for report creation and upload validation. |
| Inventory list | [`cbbb42f`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/cbbb42f6c19df258cf34a8610275a988555ed99a) | [`34d37b9`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/34d37b9d257f96ffc887946a749b77e7ea61952a) | Screen regression tests for loading and category selection. |
| Notification history | [`cbbb42f`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/cbbb42f6c19df258cf34a8610275a988555ed99a) | [`9f30085`](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/9f30085b85471a298b5bf23d8c4d0dc807a8c64b) | Screen regression tests for history filters and data loading. |

---

## Design Principles & Software Quality Metrics

### SOLID, Cohesion & Coupling in Practice

This section explains each design principle in plain terms and shows where it is applied in BizFlow's code. The measured values (LCOM, fan-in/fan-out, DIT and others) that support it are in the **Quantitative Quality Metrics** and **Frontend Structural Metrics** sections below.

#### 1. Single Responsibility Principle (SRP)

**What it means:** a class (or module) should have **one job**, so it has only one reason to change.

**How BizFlow follows it:**
- **Business rules are kept apart from data access.** In each pair below, a change to a rule touches one class and a change to a database query touches the other:
  - `ProcurementAnomalyDetector` contains only the anomaly rules (median comparison, duplicate check). `ProcurementAnomalyService` loads the purchases, checks the user's business and saves reviews.
  - `InventoryForecaster` contains only the forecast maths (daily usage, days left, reorder quantity). `InventoryForecastService` loads stock and usage data.
- **Larger features are split into small classes with one job each:**
  - **Export:** `AnalysisExportService` collects the data, `AnalysisExportWriter` formats it as CSV/PDF and `AnalysisExportPdf` draws the PDF.
  - **Password reset:** `PasswordResetService` runs the flow, `PasswordResetCodes` creates and checks codes, `PasswordResetMailer` sends the email and `PasswordResetTiming` handles timing.
  - **Security:** `JwtService` signs and checks tokens, `JwtFilter` reads the token on each request, `RateLimitFilter` throttles requests, `RestSecurityErrorHandler` writes 401/403 responses and `GoogleIdTokenVerifier` validates Google tokens.
- **Controllers only handle HTTP.** For example, `ProcurementAnomalyController` reads the request parameters and calls `ProcurementAnomalyService`; it contains no business logic.
- **Frontend:** each concern has its own module. For the anomalies feature:
  - `screens/analysis/AnomaliesScreen.tsx` shows the UI.
  - `services/anomalyService.ts` calls the API and validates the JSON.
  - `hooks/useApiResource.ts` manages loading, error and retry.
  - `utils/procurementAnalytics.ts` formats dates and amounts.

**Evidence:** average backend LCOM is **0.107**, the average method is **6.6** lines long and no method has a cyclomatic complexity above 10.

#### 2. Open/Closed Principle (OCP)

**What it means:** code should be **open for extension but closed for modification**. New behaviour is added without rewriting code that already works.

**How BizFlow follows it:**
- **Anomaly rules are defined in an enum.** Each `AnomalyType` carries its own threshold and the shared `meetsThreshold` check, so the detector does not need a new `if` chain for every rule:
  ```java
  public enum AnomalyType {
      HIGH_QUANTITY("2"), HIGH_SPEND("2"), PRICE_INCREASE("1.25"), POSSIBLE_DUPLICATE(null);
      public boolean meetsThreshold(BigDecimal observed, BigDecimal median) { ... }
  }
  ```
- **The "at risk" rule lives in one place.** `ForecastStatus.needsReorderWarning()` decides which statuses need a reorder warning, so the forecaster and the screens do not repeat that rule.
- **Spring Security is extended, not edited.** Our own filters are plugged into the framework's filter chain:
  ```java
  httpSecurity.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
  httpSecurity.addFilterBefore(rateLimitFilter, JwtFilter.class);
  ```
- **Frontend:**
  - `useApiResource<T>(loader)` is a generic hook. Six analysis screens reuse it unchanged by passing their own `loader` function: Forecast, Anomalies, Procurement Spending, Stock Consumption, Supplier Comparison and Equipment Reference.
  - Shared components (`ApiLoadState`, `ChartCard`, `LineChart`, `SelectField`, `Screen`) are customised through props, not edited for each screen.

#### 3. Liskov Substitution Principle (LSP)

**What it means:** a subclass must work anywhere its parent type is expected, without surprising the caller.

**How BizFlow follows it:**
- `JwtFilter` and `RateLimitFilter` extend Spring's `OncePerRequestFilter`. The security filter chain runs them exactly like any other filter.
- `AuthenticationService` implements Spring's `UserDetailsService`. Spring's `AuthenticationManager` uses it without knowing our class; at startup the log shows *"Global AuthenticationManager configured with UserDetailsService bean with name authenticationService"*.
- `GoogleAuthenticationException` extends Spring's `AuthenticationException`, so a failed Google sign-in goes through the same error handling as any other failed login.
- `RestSecurityErrorHandler` implements `AuthenticationEntryPoint` and `AccessDeniedHandler`, and Spring uses it wherever those types are expected.
- The entities `Alert`, `Staff`, `Equipment`, `Expense`, `StockTransaction` and `BusinessLocation` extend `BaseEntity` and keep its behaviour unchanged.

**Evidence:** the maximum inheritance depth (DIT) is **1**, so hierarchies are shallow, and no subclass changes what its parent's methods mean.

#### 4. Interface Segregation Principle (ISP)

**What it means:** a class should not be forced to depend on methods it does not use. Many small, focused interfaces are better than one large one.

**How BizFlow follows it:**
- **Small repositories instead of one large data-access class.** Each aggregate has its own repository: 13 Spring Data repository interfaces (for example `InventoryRepository`, `StockTransactionRepository`, `ExpenseRepository`) plus the JDBC repositories `AnomalyReviewRepository` and `AuditReportRepository`. Each service uses only the repositories it needs; for example, `InventoryForecastService` uses only `InventoryRepository`, `StockTransactionRepository` and `AuthRepository`.
- **Small, focused interfaces for errors:** `RestSecurityErrorHandler` implements two small Spring interfaces, `AuthenticationEntryPoint` (401) and `AccessDeniedHandler` (403), instead of one broad error interface.
- **Frontend:**
  - There is one service module per feature (`anomalyService`, `forecastService`, `expenseService`, `equipmentService`, `auditReportService`, …), so a screen imports only the functions it needs.
  - Component props are kept small. For example, `ApiLoadState` only takes `loading`, `error`, `retry` and the optional `empty` / `emptyMessage`.

#### 5. Dependency Inversion Principle (DIP)

**What it means:** high-level code should depend on **abstractions** that are passed in (injected), not create or hard-wire concrete implementations itself.

**How BizFlow follows it:**
- **Constructor injection:** services and controllers declare `private final` dependencies and receive them through the constructor (`@RequiredArgsConstructor`). Nothing in the business layer creates its dependencies with `new`, so unit tests can pass in Mockito mocks.
- **Services depend on abstractions:**
  - Spring Data repository **interfaces**, whose implementations Spring generates at runtime.
  - `java.time.Clock` in `InventoryForecastService` and `EquipmentService`, so tests can fix "today".
  - `ApplicationEventPublisher` in `PasswordResetCodes`.
  - `JavaMailSender` (through `ObjectProvider`) in `PasswordResetMailer`.
- **Frontend:**
  - Screens never call `fetch`; they depend on service functions.
  - Service modules build on the shared `requestJson` / `apiFetch` in `services/apiClient.ts`.
  - `useApiResource` receives its `loader` as a parameter.
  - `AnomaliesScreen` accepts an injectable `today` prop, so tests can control the date.

#### Cohesion

**What it means:** cohesion describes how closely the parts of one class belong together. In a highly cohesive class, all methods work on the same data for **one purpose**.

**How it is measured:** with **LCOM (Lack of Cohesion of Methods)**, which checks whether a class's methods use the same fields. `0.00` means fully cohesive and `1.00` means not cohesive, so lower is better.

**How BizFlow achieves it:**
- Each feature is split into small classes with one purpose (see SRP above).
- Services such as `StockService` keep all their methods (`receive`, `remove`, `adjust`) working on the same fields (`transactionRepository`, `inventoryRepository`, `alertNotifier`) for one job, stock movements. This gives LCOM **0.00**.

**Result:**
- Average LCOM is **0.107**.
- **54 of 68** measurable classes have LCOM **0.00**.
- **63 of 68** are below **0.50**.
- The 5 classes above 0.50 are stateless helpers, a Spring configuration class and a JPA entity. Their LCOM is high only because they have no instance fields, not because they mix responsibilities.
- Full values and explanations are in the **Quantitative Quality Metrics** section below.

#### Coupling

**What it means:** coupling describes how much one class depends on others. **Low coupling** means a change in one class rarely forces changes in others.

**How BizFlow keeps coupling low:**
- **Strict layers:** `controller → service → repository → entity`.
  - Controllers never use repositories or entities directly.
  - The API receives and returns DTOs only (for example `EquipmentResponse.from(entity)`), so database classes never leak into the API.
  - No `repository`, `entity`, `dto` or `enums` class depends on a `service` or `controller`.
- **Thin controllers:** each controller depends on only 1–3 classes. `ProcurementAnomalyController` depends on exactly one service.
- **Events instead of direct calls:** `PasswordResetCodes` publishes a `PasswordResetRequestedEvent`, and `PasswordResetMailer` reacts with `@TransactionalEventListener`. No class calls the mailer directly (fan-in **0**), so creating a reset code does not depend on how the email is sent.
- **A notifier between features:** `StockService` only calls `InventoryAlertNotifier.notifyOnStockChange(item, before)` and does not know how alerts are stored or shown.
- **Pure logic with no framework dependencies:** `ProcurementAnomalyDetector` (fan-out **1**) and `InventoryForecaster` (fan-out **2**) use no repositories, Spring classes or HTTP types.
- **Frontend:**
  - Dependencies point one way only:
    ```
    navigation ──► screens ──► components ──► hooks / theme
                      │
                      ├──► hooks ──► context ──► services
                      │
                      └──► services ──► apiClient / utils / types / config
    ```
  - **0** `services/` modules import screens, components or hooks.
  - **0** `components/` modules import services.
  - There are **0** circular imports.
  - The average module imports **3.64** other project modules.

**Result:**
- Average backend fan-out is **1.54**.
- **91 of 108** classes depend on 3 or fewer other classes.
- There are **0** cyclic dependencies between packages.

### Quantitative Quality Metrics (DesigniteJava v2.9.1 — Backend `src/main/java`)

- **Smell Summary:** **6** Architecture, **24** Design, **3** Implementation
- **Cyclic Dependencies:** **`0`** (both Java backend packages and TypeScript frontend module graph)
- **Long Methods (Backend):** **`0`**
- **Automated Tests (Backend):** **631 / 631 passed** (**95.63%** line coverage, **81.68%** branch coverage via JaCoCo)
- **Lack of Cohesion of Methods (LCOM)** *(0.00 = maximally cohesive, 1.00 = no cohesion)*:
  - **Average LCOM (68 measured classes):** **`0.107`** (high cohesion)
  - **Classes with LCOM `< 0.50`:** **63 / 68 (92.6%)**
  - **Classes with LCOM `>= 0.50`:** `SecurityConfig` (`0.80`, Spring `@Configuration` bean factory), `AnalysisExportWriter` (`0.89`, stateless CSV/PDF helper), `AuditPdfFieldExtractor` (`0.67`, stateless PDF field parser), `ExpenseMonth` (`1.00`, single static `parse` utility) and `User` (`1.00`, JPA entity using Lombok accessors)

| Key Backend Class | LCOM | WMC | LOC | Fan-In | Fan-Out | Notes |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| `ConsumptionAnalysisService` | `0.00` | 37 | 196 | 2 | 5 | High cohesion; well-decomposed helper methods |
| `ProcurementAnalysisService` | `0.00` | 17 | 104 | 2 | 3 | High cohesion, low coupling |
| `ExpenseService` | `0.00` | 36 | 168 | 1 | 8 | High cohesion across expense categories |
| `StockService` | `0.00` | 18 | 129 | 3 | 7 | Cohesive stock movement transactions |
| `GoogleAuthService` | `0.00` | 3 | 34 | 1 | 2 | Clean separation of verification & persistence |
| `InventoryAlertNotifier` | `0.00` | 16 | 82 | 2 | 4 | Focused SRP alert trigger |
| `AlertService` | `0.00` | 14 | 97 | 2 | 6 | Per-user alert filtering & read tracking |
| `RoleService` | `0.25` | 17 | 73 | 3 | 7 | High cohesion role audit & assignment |
| `SecurityConfig` | `0.80` | 5 | 49 | 0 | 3 | Spring `@Configuration` bean factory (expected) |
| `InventoryController` | `0.00` | 6 | 21 | 0 | 1 | Thin REST controller delegating to `InventoryService` |

### Frontend Structural Metrics (`frontend/src` — 120 source files, 13,857 LOC)
- **Cyclic Module Dependencies (`npx madge --circular --extensions ts,tsx src`):** **0 errors**
- **TypeScript Strict Check (`npx tsc --noEmit`):** **0 errors**
- **ESLint (`npm run lint`):** **0 errors / 0 warnings**
- **Automated Tests (`npm test -- --runInBand --coverage --coverageReporters=text-summary`):** **51 / 51 Jest suites passed (356 / 356 tests)**
- **Copy/Paste Duplication (`npx jscpd src --ignore "**/__tests__/**" --min-lines 10 --min-tokens 50`):** **0.57%** (79 duplicated lines across 6 incidental TSX clones; **0.00%** in `.ts` files)
- **Dead Code & Unused Exports (`npx knip`):** **0 unused runtime dependencies**, **0 unused exports**, **0 unused exported types**

---

## Code Smell Analysis Reports

### Frontend (TypeScript)

Analyzed with **`madge`** (circular dependencies), **`jscpd`** (copy/paste duplication), **`knip`** (dead code, unused exports, and unused dependencies), **`eslint`** (lint hygiene), and **`tsc --noEmit`** (strict typing). Actionable smells were refactored by extracting shared modules (`PickerModal`, `AnalysisPeriodControls`, `jsonValidation`), uninstalling unused runtime dependencies (`@react-native/new-app-screen`, `base-64`), removing dead code and unused barrel re-exports, tightening module-private exports, and resolving shadowed-variable and inline-style lint warnings.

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

### Backend (Java)

DesigniteJava Professional 2.9.1 scanned production Java under `backend/src/main/java` (**6** Architecture, **24** Design, **3** Implementation findings). Full scanner CSVs: [ArchitectureSmells.csv](docs/code-quality/backend/ArchitectureSmells.csv), [DesignSmells.csv](docs/code-quality/backend/DesignSmells.csv), [ImplementationSmells.csv](docs/code-quality/backend/ImplementationSmells.csv).

Each retained finding is categorized by one of three retention bases:
- **False positive** — The flagged type has a verified runtime/framework use despite the scanner reporting it as unused.
- **Specific purpose** — Identifies the API, persistence, or code responsibility the current structure serves.
- **Trial increased findings** — A tested structural change increased the overall smell count and was reverted.

#### Architecture (6)

| Component | Finding | Evidence from scanner | Reason retained | Retention basis |
| --- | --- | --- | --- | --- |
| `controller` | Feature Concentration | Package-level finding | A source-only trial grouped all controllers with their feature services. The concentration finding moved from the controller package to the expense package, leaving the architecture count at six. | Specific purpose |
| `entity` | Feature Concentration | Package-level finding | The shared persistence layer owns the stock, alert, expense, and staff mappings. These entities participate in cross-feature associations and Hibernate startup schema validation. | Specific purpose |
| `enums` | Feature Concentration | Package-level finding | Shared domain values serve Jackson request binding, persisted string values, and qualified JPQL enum references across multiple features. | Specific purpose |
| `repository` | Feature Concentration | Package-level finding | Shared data access serves authentication, stock, expenses, and other use cases. The inventory package trial introduced cycles when related repositories and entities moved together. | Trial increased findings |
| `service.inventory` | Scattered Functionality | `service`, `repository` | Inventory and stock services depend on shared repositories and business membership lookup. Keeping those dependencies visible preserves the existing ownership boundaries. | Specific purpose |
| `service.inventory` | Scattered Functionality | `service`, `entity`, `repository` | Inventory models also support stock transactions and analytics. Moving the core inventory models, repositories, and controller together introduced two package dependency cycles and increased the architecture count from seven to thirteen in the trial. | Trial increased findings |

#### Design (24)

The final design total is 24. Seven of the eight Unutilized Abstraction findings are false positives for unused code. These types are used through Spring registration, request binding, or event delivery. The remaining Unutilized Abstraction flag is `BusinessLocation`, which has no direct application caller and is retained as part of JPA schema validation. The other 16 findings cover 10 small abstractions and six mapped models retained for their existing responsibilities. These judgments apply to the current API and persistence contracts.

| Class | Finding | Reason retained | Source | Retention basis |
| --- | --- | --- | --- | --- |
| `config.SecurityConfig` | Unutilized Abstraction | Spring loads the security filter chain and authorization rules from this configuration at startup. | [SecurityConfig.java line 25](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/config/SecurityConfig.java#L25) | False positive |
| `documentation.OpenApiConfig` | Unutilized Abstraction | Spring registers the OpenAPI bean that documents bearer authentication and the business header. | [OpenApiConfig.java line 16](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/documentation/OpenApiConfig.java#L16) | False positive |
| `entity.Alert` | Broken Modularization | The entity stores alert content and the source reference. The earlier factory trial introduced a Broken Hierarchy finding. Alert creation and its transactional write remain in the alert service. | [Alert.java line 22](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/Alert.java#L22) | Specific purpose |
| `entity.BaseEntity` | Unnecessary Abstraction | The mapped superclass shares identity, business ownership and creation timestamps across entities. | [BaseEntity.java line 15](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/BaseEntity.java#L15) | Specific purpose |
| `entity.BusinessLocation` | Unutilized Abstraction | Application Java has no direct caller. The JPA mapping remains part of startup schema validation for the existing business locations table. The staff table still has a foreign key to that table. | [BusinessLocation.java line 20](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/BusinessLocation.java#L20) | Specific purpose |
| `entity.BusinessLocation` | Broken Modularization | This JPA model validates the location table at startup. Staff references that table through a database foreign key. | [BusinessLocation.java line 20](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/BusinessLocation.java#L20) | Specific purpose |
| `entity.Equipment` | Unnecessary Abstraction | Equipment has its own table, repository, and repair-date lifecycle. Maintenance expenses refer to its identity. | [Equipment.java line 16](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/Equipment.java#L16) | Specific purpose |
| `entity.Equipment` | Broken Modularization | The mapped type stores equipment details and the latest repair date. Repair-date validation uses the service clock and remains in the equipment use case. The entity factory trial also introduced a Broken Hierarchy finding. | [Equipment.java line 16](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/Equipment.java#L16) | Specific purpose |
| `entity.Expense` | Broken Modularization | The mapped type holds category-specific financial fields. The service validates the request and calculates amounts before persistence. The trial that moved cost assignment into the entity introduced a hierarchy finding. | [Expense.java line 15](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/Expense.java#L15) | Specific purpose |
| `entity.Staff` | Broken Modularization | The mapped type stores business membership profile fields and a persistence-managed update timestamp. | [Staff.java line 18](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/Staff.java#L18) | Specific purpose |
| `entity.StockTransaction` | Broken Modularization | The mapped type is the audit record for a stock movement. The service holds the inventory lock and calculates the before and after quantities. The trial that moved quantity assignment into the entity introduced a hierarchy finding. | [StockTransaction.java line 16](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/StockTransaction.java#L16) | Specific purpose |
| `entity.auth.RoleAuditLog.Action` | Unnecessary Abstraction | The names define role audit actions and are stored as audit data. | [RoleAuditLog.java line 45](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/entity/auth/RoleAuditLog.java#L45) | Specific purpose |
| `enums.AlertCategory` | Unnecessary Abstraction | The enum defines persisted alert categories and the allowed category values for alert filtering. | [AlertCategory.java line 4](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/AlertCategory.java#L4) | Specific purpose |
| `enums.AlertSeverity` | Unnecessary Abstraction | The enum defines persisted severities and the allowed severity values for alert filtering. | [AlertSeverity.java line 4](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/AlertSeverity.java#L4) | Specific purpose |
| `enums.AnomalyReviewOutcome` | Unnecessary Abstraction | The enum constrains the submitted review to VALID or ERROR and matches the values stored in the review history. | [AnomalyReviewOutcome.java line 4](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/AnomalyReviewOutcome.java#L4) | Specific purpose |
| `enums.AnomalyReviewOutcome` | Unutilized Abstraction | Jackson binds the review outcome, and the review repository stores and reloads the enum names. | [AnomalyReviewOutcome.java line 4](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/AnomalyReviewOutcome.java#L4) | False positive |
| `enums.RemovalReason` | Unnecessary Abstraction | The enum constrains removal requests to USED, WASTED, or SOLD and supplies the value written to stock history. | [RemovalReason.java line 3](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/RemovalReason.java#L3) | Specific purpose |
| `enums.RemovalReason` | Unutilized Abstraction | Jackson binds the reason in stock removal requests. StockService writes the selected enum name to the movement record. | [RemovalReason.java line 3](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/RemovalReason.java#L3) | False positive |
| `enums.StockTransactionType` | Unnecessary Abstraction | The enum distinguishes receipts, removals, and adjustments in persisted stock history and procurement queries. | [StockTransactionType.java line 3](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/enums/StockTransactionType.java#L3) | Specific purpose |
| `exception.handler.BizFlowExceptionHandler` | Unutilized Abstraction | Spring MVC discovers this advice and invokes it for its registered exception types. | [BizFlowExceptionHandler.java line 40](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/exception/handler/BizFlowExceptionHandler.java#L40) | False positive |
| `exception.handler.ExpenseAndEquipmentExceptionHandler` | Unutilized Abstraction | Spring MVC discovers this scoped advice for equipment, expense, and other-expense errors. | [ExpenseAndEquipmentExceptionHandler.java line 23](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/exception/handler/ExpenseAndEquipmentExceptionHandler.java#L23) | False positive |
| `service.analytics.AnalysisExportService.Report` | Unnecessary Abstraction | The enum constrains report selection and dispatch to the supported report sections. | [AnalysisExportService.java line 25](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/service/analytics/AnalysisExportService.java#L25) | Specific purpose |
| `service.analytics.AnalysisExportService.Format` | Unnecessary Abstraction | The enum pairs CSV and PDF choices with their media types and filename extensions. | [AnalysisExportService.java line 39](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/service/analytics/AnalysisExportService.java#L39) | Specific purpose |
| `service.passwordreset.PasswordResetMailer` | Unutilized Abstraction | Spring invokes this component asynchronously through its after-commit event listener. | [PasswordResetMailer.java line 17](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/blob/ca1a03302af75a7320adcb2db26e468e6bf5bcf3/backend/src/main/java/com/bizflow/bizflow/service/passwordreset/PasswordResetMailer.java#L17) | False positive |

#### Implementation (3)

A method repeated in the CSV is listed with its occurrence count. The CSV has the full detector reason and source line.

| Class | Finding | Methods | Reason retained | Retention basis |
| --- | --- | --- | --- | --- |
| `controller.AlertController` | Long Parameter List | `list` | The signature declares independent optional HTTP filters and existing pagination defaults. Keeping individual parameters preserves Spring MVC conversion and per-field errors. | Specific purpose |
| `controller.ConsumptionAnalysisController` | Long Parameter List | `consumption` | Spring MVC binds required dates and optional filters independently. A model-attribute trial returned 200 for missing dates in the controller test and changed the error messages for malformed dates and unknown groupings. The original binding was restored. | Specific purpose |
| `controller.StockHistoryController` | Long Parameter List | `history` | The HTTP signature keeps principal, item, type, page and size binding. The controller already passes one filter object to the service. | Specific purpose |

---

## Clean Code Practices

BizFlow follows clean code practices across the backend and frontend. The table below shows a few examples from the codebase.

| Feature | Practice | Example |
| --- | --- | --- |
| Inventory | Small methods | Stock movements call named helpers to resolve the caller's business and normalize optional text. The movement methods own the transaction. [StockService.java](backend/src/main/java/com/bizflow/bizflow/service/inventory/StockService.java) |
| Expenses | Named constants and predicates | Expense validation names its money scale and allowed year bounds. Predicates such as `hasMaintenanceUpdateFields` make the category-specific validation rules visible. [ExpenseService.java](backend/src/main/java/com/bizflow/bizflow/service/expense/ExpenseService.java) |
| Equipment | Guard clauses and an injectable clock | Repair-date updates reject invalid dates before writing. An injected `Clock` gives tests a fixed date for checking the future-date rule. [EquipmentService.java](backend/src/main/java/com/bizflow/bizflow/equipment/EquipmentService.java) |
| Analytics | Descriptive names and calculations outside JSX | The supplier chart computes `barHeight` before rendering so the markup reads directly as a style assignment. [SupplierPriceChart.tsx](frontend/src/screens/analysis/SupplierPriceChart.tsx) |
| Analytics | Validate data at the API boundary | The supplier parser validates response shape, dates, and numeric values before returning data to screens. The daily and monthly points have distinct names. [analysisService.ts](frontend/src/services/analysisService.ts) |
| Audit | Comments explaining rationale | The uploader explains why it copies Android content URIs to a cache file. The multipart upload needs a file whose length Android can determine. [AuditUploadScreen.tsx](frontend/src/screens/audit/AuditUploadScreen.tsx) |
| Audit | No double negatives in conditions | The uploader uses the direct condition `error.length > 0` to decide whether to render the alert. The condition reads as a check for a nonempty error message. [AuditUploadScreen.tsx](frontend/src/screens/audit/AuditUploadScreen.tsx) |
| Shared HTTP client | Centralized error handling and cleanup | The API client distinguishes timeouts, transport failures, and HTTP validation errors. Its `finally` block clears the timer and removes the abort listener. [apiClient.ts](frontend/src/services/apiClient.ts) |

---

## AI Usage Disclosure

Portions of this project were developed with the assistance of generative AI coding tools, including **Google Antigravity (Gemini)**, **Claude Code**, and **ChatGPT Codex**.

- **Scope of Assistance:** Across the project lifecycle, AI tools were used to assist with feature implementation and debugging, UI refactoring, shared component extraction and code smell remediation (`jscpd`, `knip`, `eslint`, `DesigniteJava`), unit test scaffolding, rebase conflict resolution, and documentation drafting.
- **Attribution Note:** Per-commit `Co-Authored-By:` trailers and merge request disclosure notes were used inconsistently through development. Because of this, this section serves as the project-wide disclosure covering all AI-assisted contributions in the repository.
- **Human Review & Verification:** All architectural decisions, requirements alignment, code reviews, and merge approvals were conducted by the project authors. All AI-assisted changes were reviewed by team members, verified against automated test and lint suites (Maven/JUnit, Jest, ESLint, TypeScript), and tested locally / on Android emulators prior to merging. The authors take full responsibility for all code and documentation in this repository.
