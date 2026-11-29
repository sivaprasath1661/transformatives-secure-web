# TRANSFORMATIVES Secure Web

A role-based logistics and shipment-management application built as a Secure Web development project. Customers can create and track shipments; administrators can manage and assign shipments; assigned couriers can advance delivery statuses.

## Technology stack

| Layer | Technology |
| --- | --- |
| Frontend | React, Vite |
| Backend | Java 21, Spring Boot 4.1.2, Spring Security, Spring Data JPA |
| Database | MySQL 8 |
| Build and test | Maven, npm, JUnit, Spring Security Test / MockMvc |
| Version control | Git |

## Main features

- **Customer:** register, sign in, book shipments, view and track their own shipments, and cancel eligible pending shipments.
- **Administrator:** view shipments across customers, assign pending shipments to couriers, and manage delivery status.
- **Courier:** see shipments assigned to their own account and advance eligible deliveries through the permitted status workflow.
- **Audit trail:** record shipment status changes and courier assignments.
- **Dashboards:** show role-appropriate shipment information and actions.

### Shipment workflow

```text
PENDING → IN_TRANSIT → DELIVERED
    |
    └──→ CANCELLED  (eligible customer cancellation before dispatch)
```

Permissions and transition preconditions are enforced on the server, not solely by the frontend.

## Security controls

- **Authentication:** Spring Security session-based authentication; passwords stored as BCrypt hashes.
- **Role-based access control:** server-side CUSTOMER, ADMIN and COURIER endpoint restrictions.
- **Object-level authorisation:** customers are restricted to their own shipments; couriers are restricted to shipments assigned to their account.
- **Cross-site request forgery (CSRF):** CSRF protection for state-changing requests.
- **SQL injection prevention:** Spring Data JPA repository queries use bound parameters rather than string-concatenated SQL. Targeted HTTP SQL injection regression tests cover selected inputs.
- **Input validation:** backend validation applies to registration and shipment request fields; the frontend provides additional feedback.
- **Race-condition protections:** conditional database updates guard cancellation, assignment and courier status transitions.
- **Auditability:** changes to status and courier assignment are recorded in history tables.

> Scope note: These controls reduce identified risks; passing tests does not establish that the application is free of vulnerabilities.

## Repository structure

```text
transformatives-secure-web/
├── backend/                  # Spring Boot API and persistence
│   ├── src/main/             # Application source
│   ├── src/test/             # Automated tests
│   ├── database/             # Database migration scripts
│   └── pom.xml
├── frontend/                 # React/Vite user interface
└── README.md
```

## Prerequisites

- Java Development Kit (JDK) 21
- Maven
- Node.js and npm compatible with the project's frontend dependencies
- MySQL 8

## Run locally

### 1. Prepare MySQL

Ensure MySQL 8 is installed and running. Open the MySQL command-line client with an administrator account:

```powershell
mysql -u root -p
```

Create the database and a dedicated application user in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS transformatives_secure;
CREATE USER IF NOT EXISTS 'transformatives_app'@'localhost' IDENTIFIED BY 'YOUR_CHOSEN_PASSWORD';
GRANT ALL PRIVILEGES ON transformatives_secure.* TO 'transformatives_app'@'localhost';
```

Replace `YOUR_CHOSEN_PASSWORD` with a password you choose. Enter the same password when prompted in Step 2.

Apply the required database setup and migration scripts from `backend/database/`. Check the scripts and their execution order before running them against a new database.

Do **not** commit database passwords, `.env` files containing secrets, or populated database exports.

### 2. Start the backend

In **PowerShell**:

```powershell
cd backend
$env:DB_USERNAME = "transformatives_app"
$env:DB_PASSWORD = Read-Host "Enter MySQL application password"
mvn spring-boot:run
```

The local API runs at `http://localhost:8181` under the current development configuration.

### 3. Start the frontend

Open a second terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser.

**Important:** These are local development addresses. The application is not yet a publicly hosted HTTPS service.

## Automated verification

Backend:

```powershell
cd backend
mvn clean test
```

Frontend:

```powershell
cd frontend
npm run lint
npm run build
```
## Testing

The application was tested using automated backend tests, including security checks for authentication, role-based access, CSRF protection and SQL injection. The frontend code quality and production build checks were also successfully completed.

## Manual security test scenarios

Use test accounts and synthetic shipment data only.

| Scenario | Expected behaviour |
| --- | --- |
| Anonymous user requests protected shipment API | Request rejected |
| Customer requests an admin-only API | Access denied |
| Customer requests another customer's shipment | No shipment data disclosed |
| Courier attempts to update a shipment assigned to a different courier | Update rejected; shipment unchanged |
| State-changing request without a valid CSRF token | Request rejected |
| Repeat cancellation or invalid delivery status transition | Update rejected; no invalid state change |
| Login or tracking identifier contains a SQL injection payload | No authentication bypass or unintended shipment modification |

## Academic context

Created as a Secure Web application project to demonstrate practical implementation and verification of authentication, authorisation, safe data access, request integrity, and audit controls.
