# Backend refactoring report

## Smells left without refactoring

Both Professional scans analyzed only production Java under `backend/src/main/java`. The baseline is development commit `a819d2e`. The final results refer to backend refactoring commit [ca1a033](https://git.cs.dal.ca/courses/2026-fall/csci-5308/group05/-/commit/ca1a03302af75a7320adcb2db26e468e6bf5bcf3). Counts are CSV records excluding headers.

| Professional 2.9.1 category | Development baseline | Final | Fewer findings |
| --- | --- | --- | --- |
| Architecture | 11 | 6 | 5 |
| Design | 64 | 24 | 40 |
| Implementation | 291 | 3 | 288 |

- Baseline CSVs. [architecture](../docs/code-quality/backend/before-refactoring/ArchitectureSmells.csv), [design](../docs/code-quality/backend/before-refactoring/DesignSmells.csv), [implementation](../docs/code-quality/backend/before-refactoring/ImplementationSmells.csv).
- Final CSVs. [architecture](../docs/code-quality/backend/after-refactoring/ArchitectureSmells.csv), [design](../docs/code-quality/backend/after-refactoring/DesignSmells.csv), [implementation](../docs/code-quality/backend/after-refactoring/ImplementationSmells.csv).

Every retained row must have one of the following reasons under the current HTTP, persistence, and transaction contracts.

- **False positive** means the flagged type has a verified use despite the scanner reporting it as unused.
- **Specific purpose** identifies the API, persistence, or code responsibility the current structure serves.
- **Trial increased findings** records a tested package move that increased the overall architecture count and was reverted.

These reasons apply to the current source and tested alternatives. A broader redesign may change the tradeoffs.

### Architecture

| Component | Finding | Evidence from scanner | Reason retained | Retention basis |
| --- | --- | --- | --- | --- |
| `controller` | Feature Concentration | Package-level finding | A source-only trial grouped all controllers with their feature services. The concentration finding moved from the controller package to the expense package, leaving the architecture count at six. | Specific purpose |
| `entity` | Feature Concentration | Package-level finding | The shared persistence layer owns the stock, alert, expense, and staff mappings. These entities participate in cross-feature associations and Hibernate startup schema validation. | Specific purpose |
| `enums` | Feature Concentration | Package-level finding | Shared domain values serve Jackson request binding, persisted string values, and qualified JPQL enum references across multiple features. | Specific purpose |
| `repository` | Feature Concentration | Package-level finding | Shared data access serves authentication, stock, expenses, and other use cases. The inventory package trial introduced cycles when related repositories and entities moved together. | Trial increased findings |
| `service.inventory` | Scattered Functionality | `service`, `repository` | Inventory and stock services depend on shared repositories and business membership lookup. Keeping those dependencies visible preserves the existing ownership boundaries. | Specific purpose |
| `service.inventory` | Scattered Functionality | `service`, `entity`, `repository` | Inventory models also support stock transactions and analytics. Moving the core inventory models, repositories, and controller together introduced two package dependency cycles and increased the architecture count from seven to thirteen in the trial. | Trial increased findings |

### Design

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

### Implementation

A method repeated in the CSV is listed with its occurrence count. The CSV has the full detector reason and source line.

| Class | Finding | Methods | Reason retained | Retention basis |
| --- | --- | --- | --- | --- |
| `controller.AlertController` | Long Parameter List | `list` | The signature declares independent optional HTTP filters and existing pagination defaults. Keeping individual parameters preserves Spring MVC conversion and per-field errors. | Specific purpose |
| `controller.ConsumptionAnalysisController` | Long Parameter List | `consumption` | Spring MVC binds required dates and optional filters independently. A model-attribute trial returned 200 for missing dates in the controller test and changed the error messages for malformed dates and unknown groupings. The original binding was restored. | Specific purpose |
| `controller.StockHistoryController` | Long Parameter List | `history` | The HTTP signature keeps principal, item, type, page and size binding. The controller already passes one filter object to the service. | Specific purpose |

## Smells refactored

### Password reset code lifecycle

Moved reset-code issuance, verification, failed attempts, and invalidation into one component. The password reset service still owns the transaction, verifies the account, and updates the password and token version in the original order. The shared invalid-code error and after-commit email event are preserved.

The final backend-only scan reports six architecture, 24 design, and three implementation findings. It removed the reset service constructor finding with no new findings. The export format trial left the design count unchanged, so the original rendering dispatch was retained. The full backend suite passed 631 tests against isolated MySQL. After the final local statement split, the 17 password reset service and security tests passed on the scanned source.

### Alert read-receipt identity

Reviewed all 25 prior design CSV rows against their source declarations and current uses. The alert read-receipt key is now an immutable embeddable record. It still maps to `alert_id` and `user_id`, and the repository continues to look up receipts by both values.

The final production-source scan removed one Unnecessary Abstraction finding with no new findings. It reports six architecture, 24 design, and four implementation findings. A clean Maven run passed all 631 backend tests against isolated MySQL, including alert receipt persistence and user-scoped alert filtering.

### Google sign-in, audit PDF fields, and reset email

- Google sign-in verifies the token before starting the database transaction. An account component owns lookup, linking, registration, and token issuance. The service still uses the same transaction template and retries after the same data-integrity exception.
- Audit PDF fields now pair aliases and text parsing rules with their result types. Label order, multiline handling, and output limits remain the same.
- The single reset email implementation is now a concrete listener. It retains the existing bean name, asynchronous execution, and after-commit delivery.

The backend-only scan removed one Unnecessary Abstraction and one Long Parameter List finding. The mail listener remains in the scan as Unutilized Abstraction because Spring invokes it through event registration. Final counts are six architecture, 25 design, and four implementation findings. A clean Maven run passed all 631 backend tests against isolated MySQL. The new mail listener tests verified delivery on a separate thread after commit and no delivery after rollback.

### Shared password validation

Signup and password reset now apply the same composed password constraint. The underlying pattern and error message are preserved, and both request schemas explicitly expose the same pattern in OpenAPI.

The production-source scan removed one Unutilized Abstraction finding with no new findings. It reports six architecture, 26 design, and five implementation findings. A clean Maven run passed 628 backend tests against isolated MySQL. A separate focused regression test verified the password field, message, and underlying pattern violation for both requests.

### Google verifier wiring and average-stock projection

- Spring configures the Google verifier through its constructor. The client ID list and timeout defaults stay the same. The verifier owns its private decoder and uses the existing lazy signing-key retrieval.
- The native average-stock query returns an immutable typed record. The query and its item ID and average quantity columns stay the same. Callers and test fixtures read the record directly.

The final production-source scan removed two Unutilized Abstraction findings with no new findings. It reports six architecture, 27 design, and five implementation findings. All 628 backend tests passed in a clean Maven run against isolated MySQL, including Google verifier wiring and native average-stock projection tests.

### Expense and equipment error handling

Extended the shared controller advice to expense requests, consolidating validation formatting and response-status handling. Each controller still has its original malformed-body message. The expense controller handles its own missing and invalid parameter errors so the category message stays scoped to that controller.

The production-source scan reports one fewer Unutilized Abstraction finding after matching the shared advice to the two prior classes. The final counts are six architecture, 29 design, and five implementation findings. All 628 backend tests passed in a clean Maven run against isolated MySQL, including exact malformed-body messages for equipment, expenses, and other expenses.

### Registration and analytics responses

- A registration component creates the business and staff membership inside the existing sign-up transaction. The authentication service still saves the user first and assigns the default role after membership creation.
- Forecast and procurement spending builders give the response values explicit field names. The response records preserve their fields, types, and calculations.

The final production-source scan removed one Long Parameter List and two Long Statement findings. It reports six architecture, 30 design, and five implementation findings with no new findings. A clean Maven run passed all 628 backend tests against isolated MySQL, with zero failures, errors, or skips.

### Inventory identity and procurement review history

- Inventory create and edit share one identity query. Name and unit comparisons remain case-insensitive, pack size uses the same normalized value, and edit excludes the item being updated.
- The stock transaction repository now loads the business-owned receipt and its item history together using the same two queries. The analytics service still detects the anomaly and preserves the distinct responses for a missing purchase and a purchase that was not flagged.

The production-source scan removed one Feature Envy and one Long Parameter List finding. It reports six architecture, 30 design, and eight implementation findings with no new findings. All 628 backend tests passed against isolated MySQL, including the regression test for duplicate checks during inventory edits and the procurement anomaly persistence tests.

### Equipment and other-expense error handling

Combined two controller advice classes that used the same validation and response-status handling. The shared advice keeps the same controller scope and precedence. Malformed-body responses still use the message for the controller that received the request.

The production-source scan reports one fewer Unutilized Abstraction finding, with no additional finding after matching the combined advice to the two prior classes. Trials that moved alert and equipment creation into their JPA models were reverted after introducing two Broken Hierarchy findings. All 627 backend tests passed against isolated MySQL, including exact malformed-body responses for both controllers.

### Inventory stock display rule

Moved null-safe quantity and minimum-level handling and the strict below-minimum comparison into `Inventory`. Both inventory responses now share the rule. Null values still read as zero and a quantity equal to the minimum still produces `low=false` in these responses.

The final production-source scan removed one Broken Modularization finding with no new architecture, design, or implementation findings. Expense and stock-transaction model trials were reverted after introducing two Broken Hierarchy findings. All 626 backend tests passed in a clean Maven run against isolated MySQL, with zero failures, errors, or skips.

### Supplier comparison export

The full-report and supplier-only export paths fetch supplier comparisons before passing them to the same formatter. The formatter receives the comparison data and builds the same rows in the same order for CSV and PDF.

The production-source scan removed the Feature Envy finding in `AnalysisExportService.supplierSection`. It reports six architecture, 33 design, and nine implementation findings with no new findings. All 626 backend tests passed in a clean Maven run against isolated MySQL, with zero failures, errors, or skips.

### Authentication, password reset, equipment, and expense ownership

- Grouped sign-in, token issuance, authorization, and role assignment in `service.authentication`.
- Grouped password reset, its timing policy, and the transactional email event and listener in `service.passwordreset`.
- Moved equipment operations into `equipment` and expense history into the existing `service.expense` package.

The production-source scan removed one Feature Concentration finding from the shared service package. It reports six architecture, 34 design, and nine implementation findings. The design and implementation rows match the previous pass after accounting for the package moves. All 626 backend tests passed in a clean Maven run against isolated MySQL, with zero failures, errors, or skips.

### Query criteria and export rendering inputs

- Grouped alert-query criteria and the consumption selection in typed inputs. HTTP routes and parameter binding remain in the controllers, and the alert query still filters by business, user, date range and category.
- Named the expense queries for current and date-bounded lists. They preserve category and business filters, inclusive dates and the existing sort order.
- Report rows share a source descriptor. PDF drawing takes a rectangle or text style while preserving geometry, fonts, row shading and page breaks.
- Created audit summaries through the existing PDF fields and manual request models. Source values, metadata, and amount normalization are preserved.

This pass removed ten implementation findings with zero new findings. The nine remaining implementation findings consist of seven Long Parameter List and two Long Statement rows. Design remains at 34 and architecture at seven. All 626 backend tests passed in a clean Maven run against isolated MySQL, including alert filtering, expense month queries, and PDF/CSV export.

### Role matching and membership lookup

- User role checks now compare the requested name through the role entity. Assignment and revocation tests cover idempotence, authorization, locking, and auditing.
- Membership lookup separates business scope and active-user validation. Unauthorized and forbidden responses retain their original order and text. A broader change that injected the membership service into analytics was set aside because the scan reported a new cross-package finding.

This pass removed a role Unnecessary Abstraction flag and a membership Feature Envy flag. Design now has 34 findings. Architecture remains at seven and implementation at 19. The scan introduced no new findings. All 626 backend tests passed in a clean Maven run against isolated MySQL.

### Forecast service, reset timing, and report bindings

- Consolidated the forecast interface with its sole implementation after the analytics services were grouped in one package. The bean name, endpoint and export default horizon, and forecast transactions are preserved.
- Grouped password-reset timing, attempt limit, and clock in one injected policy. Existing Spring property names, defaults, time sources, and test control are preserved.
- Audit report inserts bind values to named columns. CSV output writes its existing context and measurement columns in the same order with the same escaping, separators and line endings.

This pass removed one design finding and five implementation findings, with zero new findings. Architecture remains at seven. The 19 implementation findings comprise seven Long Statement and 12 Long Parameter List rows. All 626 backend tests passed in a clean Maven run against an isolated MySQL database, including forecast export, audit persistence and password reset.

### Inventory and analytics feature boundaries

- Moved inventory operations, stock movements, and stock alerts into the inventory service package. Moved analytics, forecasting, supplier comparisons, anomaly detection, and export assembly into the analytics service package. Each package groups the services and helpers that collaborate on that feature.
- Consolidated the single-implementation alert, stock, consumption analysis, procurement spending, and procurement anomaly interfaces. Bean names and transaction boundaries are preserved. The existing forecast interface and its default horizon remain in use.
- HTTP routes, request binding, authorization, persistence queries, and result shapes remain the same. The refactor moved internal Java types and updated their callers and tests.

The Professional scanner removed one Feature Concentration finding, five Unutilized Abstraction findings, and one Long Parameter List finding. After matching relocated classes and components, it reported zero new findings. Two existing Scattered Functionality findings now refer to the inventory package. The final counts are seven architecture, 37 design, and 24 implementation. All 626 backend tests passed in a clean Maven run against an isolated MySQL database, including stock persistence, alert isolation, forecast, export, and anomaly review tests.

### Role assignment and business registration ownership

- Unified the role assignment interface and its sole implementation. The named Spring bean and its existing transactions, role checks and audit behavior are preserved.
- The business entity now owns the generated name used at registration. The prefix and timestamp value remain unchanged.

This pass removed one Unutilized Abstraction, one Unnecessary Abstraction, and one Broken Modularization finding. The Professional scan reported 42 design findings and added none. Implementation and architecture remain at 25 and eight. All 626 backend tests passed in a clean Maven run against isolated MySQL, including registration, role assignment, and role audit behavior.

### Service boundaries and injection

- Equipment, audit, inventory-expense, other-expense and password-reset services each had one implementation and no production requirement for a second binding. Each now exposes its use cases through a single Spring service class. Explicit bean names retain the previous registry names, and existing transaction annotations remain on the service methods.
- Audit parsing stays internal to the audit package. Expense month filtering stays internal to the expense package and is shared across the two expense services. The forecast interface remains in place so report export depends on its service contract.

The Professional scan reduced design findings from 50 to 45, removing five Unutilized Abstraction findings for the consolidated service implementations. After matching renamed classes to their prior identities, no new findings appeared. Implementation remains at 25 and architecture at eight. A clean Maven run passed all 626 tests against an isolated MySQL database, including Spring bean injection, audit and expense persistence, equipment endpoints, and password reset.

### Grouped inputs, report defaults and record creation

- Alert publication takes a draft, and stock history takes a filter object. Stock movements group their type, quantity change, original quantity and date. HTTP request names, validation, and the data written by these operations remain the same.
- Consumption calculations group the selected range and aggregates and mark top items on the result type. Audit and anomaly processing separate lookup failures and record assembly while retaining the original errors and export ordering.
- Forecast endpoints and exports share the existing 14-day default. Report year validation still uses the same earliest year.
- The role audit entity owns construction of a recorded role change. Existing action values, timestamp mapping and transaction boundaries remain in place.

The Professional scan removed 38 implementation findings and one design finding, with zero new findings. The final 25 implementation findings comprise 11 Long Statement and 14 Long Parameter List rows. No Magic Number flags remain. A clean Maven run on the final code passed all 626 tests with zero failures, errors, or skips against an isolated MySQL database.

### Rate limits, Google account lookup and inventory alerts

- Rate-limit rollover and cache eviction use the same window-expiry rule. The update remains atomic and the retry delay keeps the original ceiling to whole seconds.
- Google sign-in separates the linked-subject lookup, matching-email link and registration. Fallback lookups stay lazy and run in the same transaction.
- Inventory alert creation shares the business and reference mapping for low-stock and out-of-stock messages. Category creation keeps the category name and owning business together.
- Supplier analysis exposes receipt filtering, grouping and date selection as distinct steps. Expense month listing keeps its latest-first order, and the CSV header uses the existing column order and line ending.

This pass removed 15 Long Statement findings and one Unnecessary Abstraction finding, with zero added findings in either category. The architecture scan also stopped reporting the entity package's Ambiguous Interface finding. The alert receipt mapping itself was unchanged. All 626 backend tests passed in a clean run against an isolated MySQL database.

### Role ownership and PDF layout

- The user account now exposes its role names through one implementation. Role assignment, signup, and sign-in reuse that logic. The role enum maps known authority names, and unrelated Spring authorities are still ignored.
- Role audit creation and actor lookup are separate from the write and response assembly.
- PDF layout names the combined padding, alternates shading explicitly, and separates alignment from measuring text. Layout, pagination, and shading sequence are preserved.
- Audit creation separates amount normalization from the stored report metadata.

The Professional scan removed one architecture, two design, and ten implementation findings without introducing new findings in those categories. The implementation report contains 54 Long Statement, 22 Long Parameter List and two Magic Number rows. A clean run on the final code passed all 626 backend tests against an isolated MySQL database.

### Configuration boundaries, persistence projection and token flow

- Moved Google token verification and its configuration into the same integration package. Moved the OpenAPI bean into the documentation package. Spring component discovery and the existing Google, OpenAPI and security contracts are preserved.
- Converted the expense category aggregate to an immutable query projection. The constructor used by JPQL still accepts the category enum and aggregate total, and the response still maps a null total to zero.
- Separated JWT parsing, claim values, and revocation lookup while preserving signature, issuer, type, expiry and token-version checks.
- Kept receipt comparison with the purchase data it compares. Duplicate detection still checks the same item, date, normalized supplier, quantity and unit cost. Audit database mapping names the row mapping and reuses the existing columns and ordering.

This pass removed one architecture finding, one design finding, and 15 implementation findings. The OpenAPI and Google configuration flags moved with their classes, so they count as retained findings.

### Evidence for the quality rubric

- **Design principles.** Inventory endpoints delegate to the service layer. Google token verification and decoder setup share a feature boundary. Expense reads reuse one inventory mapping through a read-only projection.
- **Architecture, design and implementation.** The before and after tables use the same Professional edition and production scope. The retention tables show why each current finding remains.
- **Clean code.** Report selection, expense updates, validation responses and stock movement setup now expose their separate steps through focused methods and named intermediate values.
- **Behavior verification.** A clean Maven test run against an isolated MySQL database passed all 631 tests on the final source, with zero failures, errors, or skips. The suite includes Spring startup, Google sign-in, stock persistence, expense queries, and export behavior.

### Domain rules, configuration and response construction

- `AnomalyType` owns the existing quantity, spend and unit-cost thresholds. The detector still compares against a positive historical median and checks duplicate receipts separately.
- `ExpenseCategory` owns the rule for editing an expense date. Maintenance expenses continue to use the repair date recorded for the equipment.
- Security rule registration is separate from filter-chain assembly. Matcher precedence, role inheritance, stateless sessions, error handlers and filter order are preserved. OpenAPI documentation builds the same two security schemes and requirements.
- Token issuance names the credentials, role claims, tokens and expiry before building its response. Validation errors still merge repeated field messages in order.
- Forecast and equipment services separate repository reads from response mapping. Audit PDF parsing names the values before constructing the extracted fields.

The Professional backend scan removed 16 Long Statement and two Unnecessary Abstraction findings, with zero new findings. It reports **103 implementation, 55 design, and 11 architecture** findings. The implementation report contains 74 Long Statement, 22 Long Parameter List, and seven Magic Number rows. All 626 backend tests passed during this pass. After restoring the original review-label formatting, all 34 focused export, anomaly and expense tests passed.

### Export assembly, inventory checks and stock adjustment rules

- Export report and format enum values own the file label, extension, and media type. The download controller uses the same filename convention, content type, attachment header, and cache directive.
- Supplier and anomaly exports name the data they use to populate rows. Receipt identifiers and purchase amounts stay grouped, and the export keeps the same dates, metrics, section order and wording.
- Inventory and alert services name repository results and normalized request values before validation and mapping. Existing query arguments and error responses are preserved.
- `AdjustmentReason` owns the requirement for an explanatory note. Stock adjustments still require a note for the `OTHER` reason.

This pass removed one Unnecessary Abstraction and 12 Long Statement findings with zero new findings. DesigniteJava Professional reported 57 design, 119 implementation, and 11 architecture findings. The remaining implementation findings consist of 90 Long Statement, 22 Long Parameter List, and seven Magic Number rows. The full backend suite passed 626 tests during this pass. After the final stock-note predicate adjustment, the 55 focused stock, export, alert, and inventory tests passed.

### Reporting rules and service statements

- `ConsumptionGrouping` and `SpendingGroupBy` now own their calendar boundaries. Consumption still uses Sunday as the end of a Monday-start week, and procurement still uses Monday as the first day of its weekly bucket. Month and day boundaries are preserved.
- `ForecastStatus` now determines which statuses trigger a reorder warning. Out-of-stock and soon-to-deplete items keep their existing warning behavior.
- Audit PDF fields own their accepted label aliases. The parser still matches the longest label first, keeps multiline findings, and uses the same date formatter options.
- The password reset flow names the active-user lookup, cooldown check, and OTP hash. The credential checks, expiration times, transaction rules, and response behavior are preserved.
- The procurement anomaly detector names receipt ordering and the formatted values used in its reasons. Thresholds, rounding, and reason text are preserved.

This pass removed three Unnecessary Abstraction and nine Long Statement findings with zero new findings. The Professional counts are 58 design, 131 implementation, and 11 architecture. Of the implementation rows, 102 are Long Statement, 22 are Long Parameter List, and seven are Magic Number. All 626 backend tests passed against the final code using an isolated MySQL test database.

### Statement and SQL parameter cleanup

- Stock movements reuse the business-scoped row-lock lookup and name changes, dates, and quantities before writing the stock history.
- Supplier and consumption reports separate query results, grouping, and calculations while preserving the filtering, ordering, and rounding rules.
- Expense and anomaly services separate lookups and date calculations from validation, sorting, and response assembly.
- The anomaly review insert binds named JDBC parameters to their corresponding columns. The insert still captures its generated ID, stores reviewed timestamps as UTC, and uses the existing anomaly type and reason serialization.

The Professional rerun removed 26 Long Statement flags and 15 Magic Number flags. The implementation count fell from 181 to 140 with zero new findings. Design and architecture counts stayed at 61 and 11. The full suite passed 626 tests during this pass, including the MySQL anomaly review persistence tests. After reverting the final month-query extraction, 38 targeted expense tests passed.

### Complex methods in the Professional report

- `AnalysisExportService.export` delegates report selection and full-report assembly. It retains date validation, the sequence of the five full-report sections and CSV/PDF rendering.
- `ExpenseServiceImpl.update` delegates updates for inventory, maintenance and other expenses. It retains business scoping, validation and rounding, and maintenance expense updates leave the repair date as recorded by equipment analysis.

The Professional re-scan removed both Complex Method findings and introduced no new findings. That pass reported 181 implementation, 61 design and 11 architecture findings. The full backend suite passed 626 tests during this pass. After the final adjustment to report selection, all 26 targeted export and expense tests passed.

| Code | Refactoring and preserved behavior | DesigniteJava rows removed |
| --- | --- | --- |
| `PasswordPolicy` | Restricted the shared validation rules to the DTO package. Sign-up and password reset use the same pattern and message. | 1 design |
| `BizFlowExceptionHandler` | Used named Spring HTTP status values and a common response builder. HTTP statuses, messages, timestamps and Spring MVC headers keep their original behavior. The scoped advice also uses the shared error response builder. | 17 implementation |
| `AnalysisExportPdf` | Named the page geometry and typography values. Page breaks, margins, text positioning, and font measurements use the original values. | 28 implementation |
| `InventoryAlertNotifier` | Reused the low-stock predicate for stock and minimum-level transitions. Alert thresholds and severity decisions are preserved. | 1 implementation |
| `SupplierAnalysisService` | Named the supported date-range predicate and price precision. Inclusive date limits and weighted cost rounding stay the same. | 2 implementation |
| `AlertServiceImpl` | Separated optional date validation and UTC conversion from the query. The explicit cutoff takes precedence and the end of the selected day stays inclusive. | 1 design, 4 implementation |
| `AuditPdfFieldExtractor` | Separated label scanning and value collection, named the database amount limits, and made the pattern fallback an explicit loop continuation. Label precedence, multiline boundaries and date format order stay the same. | 6 implementation |
| `AuditReportServiceImpl` | Named the filename limits and isolated stem validation. Basenames, case-insensitive extensions and rejection messages are preserved. Named the amount scale used for manual entries. | 7 implementation |
| `ConsumptionAnalysisServiceImpl` | Named the page-size check while retaining the search limits and error handling. Named the metric precision used for ranking, weekly averages and turnover. | 4 implementation |
| `InventoryController` and `InventoryService` | Moved inventory and category reads behind the service boundary. Both GET routes keep the same business and item filters, query order and DTO mapping. | 1 implementation |
| `InventoryForecaster` | Separated observation-window length and daily usage from the forecast calculation. Thresholds, numerical scales and rounding modes are preserved. | 5 implementation |
| `StockServiceImpl` | Named the page-size check while retaining the history limits and error handling. Named the unit cost scale for received stock. | 2 implementation |
| `ProcurementAnomalyDetector` | Expressed duplicate receipt detection as an existence check and named the median and display scales. Reason order, wording and rounding stay the same. | 4 implementation |
| `InventoryItem` | Replaced the second Hibernate mapping of the inventory table and its repository with a read-only DTO projection in the existing inventory repository. The expense caller still uses the same fields, business scope and ordering. | 2 design |
| `EquipmentExceptionHandler` | Reused response construction and sorted field formatting. Equipment-specific messages and advice scope are preserved. | 5 implementation |
| `ExpenseExceptionHandler` | Reused response construction and sorted field formatting. Category errors and endpoint-specific messages keep their original statuses and bodies. | 6 implementation |
| `OtherExpenseExceptionHandler` | Reused response construction and sorted field formatting. Other-expense messages and advice scope are preserved. | 4 implementation |
| `ExpenseServiceImpl` | Shared the active-user lookup for maintenance and inventory expense creation, and reused the inventory total calculation for creation and update. Preserved precision, rounding, validation order and messages. | 3 implementation |
| `EquipmentServiceImpl` | Named the equipment cost scale and minimum repair year. | 2 implementation |
| `ExpenseMonth` | Named the four-digit year length and earliest supported year. | 2 implementation |
| `OtherExpenseServiceImpl` | Named the accepted expense year bounds and amount scale. | 3 implementation |
| `ProcurementAnalysisServiceImpl` | Named the allocation-share and money precision used in procurement analysis. | 2 implementation |

The original local analyzer reports are retained under `quality/designite/baseline` and `quality/designite/final` for historical comparison. The Professional CSVs above are the current grading evidence.
