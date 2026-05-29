# Splitwise API

A REST API for tracking shared expenses between friends and family. Built with Spring Boot 3, H2 (in-memory), and documented with Swagger / OpenAPI 3.

---

## Quick Start

```bash
./mvnw spring-boot:run
```

| URL | Purpose |
|-----|---------|
| `http://localhost:8080` | API base |
| `http://localhost:8080/swagger-ui.html` | Interactive Swagger UI |
| `http://localhost:8080/v3/api-docs` | Raw OpenAPI JSON |
| `http://localhost:8080/h2-console` | H2 database console |

Four sample users (Alice, Bob, Charlie, Diana) are seeded automatically on startup.

---

## API Reference

### Users

#### `POST /api/v1/users` — Create a user

**Request body:**
```json
{
  "name": "Alice",
  "email": "alice@example.com"
}
```

**Responses:**

| Status | Meaning |
|--------|---------|
| `201 Created` | User created successfully |
| `400 Bad Request` | `name` or `email` is missing/blank, or `email` is not a valid format |
| `409 Conflict` | A user with this email already exists |

**201 example:**
```json
{
  "id": 1,
  "name": "Alice",
  "email": "alice@example.com"
}
```

**409 example:**
```json
{
  "timestamp": "2024-01-15T10:30:00",
  "status": 409,
  "error": "Conflict",
  "message": "User already exists with email: alice@example.com",
  "path": "/api/v1/users",
  "resourceType": "User",
  "conflictField": "email",
  "conflictValue": "alice@example.com"
}
```

---

#### `GET /api/v1/users` — List all users

**Responses:**

| Status | Meaning |
|--------|---------|
| `200 OK` | Array of all users (may be empty) |

**200 example:**
```json
[
  { "id": 1, "name": "Alice", "email": "alice@example.com" },
  { "id": 2, "name": "Bob",   "email": "bob@example.com" }
]
```

---

### Transactions

#### `POST /api/v1/transactions` — Record a new expense

Records that one user (`payerId`) paid an amount on behalf of a group (`participantIds`). The total is split **equally** among all participants. The payer **must** be included in `participantIds`.

**Request body:**
```json
{
  "payerId": 1,
  "participantIds": [1, 2, 3],
  "amount": 300.00,
  "description": "Dinner at restaurant"
}
```

| Field | Type | Required | Rules |
|-------|------|----------|-------|
| `payerId` | `Long` | Yes | Must be an existing user |
| `participantIds` | `Long[]` | Yes | At least 1; all must be existing users; must include `payerId`; no duplicates |
| `amount` | `Decimal` | Yes | Must be > 0 |
| `description` | `String` | Yes | Must not be blank |

**Responses:**

| Status | Meaning |
|--------|---------|
| `201 Created` | Transaction recorded |
| `400 Bad Request` | Validation failed (missing field, negative amount, etc.) |
| `404 Not Found` | `payerId` or one of the `participantIds` does not exist |
| `422 Unprocessable Entity` | Business rule violation — payer not in participants, or duplicate participant IDs |

**201 example:**
```json
{
  "id": 1,
  "payerId": 1,
  "payerName": "Alice",
  "participantNames": ["Alice", "Bob", "Charlie"],
  "amount": 300.00,
  "splitAmount": 100.00,
  "description": "Dinner at restaurant",
  "createdAt": "2024-01-15T10:30:00"
}
```

**404 example (unknown participant):**
```json
{
  "timestamp": "2024-01-15T10:30:00",
  "status": 404,
  "error": "Not Found",
  "message": "Participant(s) with id(s) [99] not found",
  "path": "/api/v1/transactions",
  "resourceType": "Participant(s) with id(s) [99]",
  "identifier": "not found"
}
```

**422 example (payer not in list):**
```json
{
  "timestamp": "2024-01-15T10:30:00",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Payer (userId=1) must be included in the participant list. Add the payer's ID to 'participantIds'.",
  "path": "/api/v1/transactions"
}
```

---

### Balances

#### `GET /api/v1/balances` — Balance summary for all users

Returns each user's `totalPaid`, `totalOwed`, `netBalance`, and a human-readable `status`.

- **`netBalance > 0`** → user is owed money (`"IS OWED 200.00"`)
- **`netBalance < 0`** → user owes money (`"OWES 100.00"`)
- **`netBalance = 0`** → fully settled (`"SETTLED UP"`)

**200 example:**
```json
[
  {
    "userId": 1,
    "userName": "Alice",
    "email": "alice@example.com",
    "totalPaid": 300.00,
    "totalOwed": 100.00,
    "netBalance": 200.00,
    "status": "IS OWED 200.00"
  },
  {
    "userId": 2,
    "userName": "Bob",
    "email": "bob@example.com",
    "totalPaid": 0.00,
    "totalOwed": 100.00,
    "netBalance": -100.00,
    "status": "OWES 100.00"
  }
]
```

---

#### `GET /api/v1/balances/{userId}` — Balance for a specific user

**Path parameter:** `userId` — Long integer

**Responses:**

| Status | Meaning |
|--------|---------|
| `200 OK` | Balance summary for the user |
| `400 Bad Request` | `userId` is not a number (e.g. `/balances/abc`) |
| `404 Not Found` | No user with this ID |

**400 example (type mismatch):**
```json
{
  "timestamp": "2024-01-15T10:30:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Parameter 'userId' should be of type Long but received value 'abc'",
  "path": "/api/v1/balances/abc"
}
```

---

## Error Response Format

All errors follow a consistent envelope:

```json
{
  "timestamp": "2024-01-15T10:30:00.123",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Human-readable explanation of what went wrong",
  "path": "/api/v1/transactions"
}
```

Validation errors additionally include a `validationErrors` array:
```json
{
  "validationErrors": [
    {
      "field": "amount",
      "rejectedValue": "-50",
      "message": "Amount must be positive"
    }
  ]
}
```

Conflict errors (409) additionally include `resourceType`, `conflictField`, and `conflictValue`.

Not Found errors (404) additionally include `resourceType` and `identifier`.

---

## Running Tests

```bash
./mvnw test
```

Tests are split into:
- **`TransactionServiceTest`** — unit tests with mocked repositories covering all service logic
- **`UserControllerTest`** — integration tests for user creation and listing
- **`TransactionControllerTest`** — integration tests for transactions and balances (full Spring context, H2 DB)

---

## Example Walkthrough

```bash
# 1. Create three users
curl -s -X POST localhost:8080/api/v1/users \
  -H 'Content-Type: application/json' \
  -d '{"name":"Alice","email":"alice@test.com"}'

curl -s -X POST localhost:8080/api/v1/users \
  -H 'Content-Type: application/json' \
  -d '{"name":"Bob","email":"bob@test.com"}'

curl -s -X POST localhost:8080/api/v1/users \
  -H 'Content-Type: application/json' \
  -d '{"name":"Charlie","email":"charlie@test.com"}'

# 2. Alice pays Rs.300 for dinner split 3 ways (assumes IDs 1, 2, 3)
curl -s -X POST localhost:8080/api/v1/transactions \
  -H 'Content-Type: application/json' \
  -d '{"payerId":1,"participantIds":[1,2,3],"amount":300,"description":"Dinner"}'

# 3. Check all balances
curl -s localhost:8080/api/v1/balances | python3 -m json.tool

# 4. Check Bob's balance specifically
curl -s localhost:8080/api/v1/balances/2 | python3 -m json.tool
```
