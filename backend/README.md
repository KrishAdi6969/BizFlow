# Sping Boot Backend API

## Equipment APIs

Both endpoints require the existing JWT authentication headers:

```http
Authorization: Bearer <access-token>
BUSINESS_ID: <business-id-used-at-login>
```

`GET /api/equipment` returns the authenticated user's business equipment, newest
first. A business without equipment receives `[]` with HTTP 200.

`POST /api/equipment` accepts:

```json
{
  "name": "Oven",
  "company": "Samsung",
  "cost": 1200.50
}
```

Name and company are required, trimmed, and limited to 50 and 255 characters.
Cost must be positive, with at most 13 integer digits and two decimal places.
Successful creation returns HTTP 201 and the saved record:

```json
{
  "id": 1,
  "name": "Oven",
  "company": "Samsung",
  "cost": 1200.50,
  "createdAt": "2026-10-20T12:00:00Z",
  "createdBy": "owner@example.com"
}
```

The backend determines business membership and creator email from the authenticated
user. The request cannot select another business or creator. Invalid requests
return HTTP 400 using the existing `errorCode`, `errorMessage`, `timestamp` error
format. Authenticated users without business membership receive HTTP 403.

The equipment table is created by the existing `create-equipment-table` Liquibase
changeset. No additional migration or seed records are required.

Frontend integration: fetch on equipment screen entry; await the POST before
adding its returned record to the list and clearing the form. Retain entered
values on error and use each saved record's `id` as its list key.

Run the equipment controller and service tests with:

```powershell
.\mvnw.cmd '-Dtest=EquipmentServiceImplTest,EquipmentControllerTest' test
```
