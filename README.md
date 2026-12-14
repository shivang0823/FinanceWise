# FinanceWise — Personal Finance Guide & Planning Portal

FinanceWise is a full-stack personal finance web application built with a **Java 21 / Spring Boot 3.3.5** REST API backend, **MySQL 8** persistence, **Spring Security** session authentication, and a decoupled **React 18 (Vite + React Router + Bootstrap 5)** single-page application in `frontend/`.

## Features

- **User Authentication & Preferences (`/api/auth/**`)**: Registration, Sign In, Sign Out, BCrypt password hashing, cross-origin `HttpOnly` session cookies, per-user currency preference (`USD`, `EUR`, `GBP`, `INR`), and a persistent Light/Dark mode toggle.
- **Financial Dashboard (`/api/dashboard/summary`)**: Authenticated overview aggregating total budget plans, active savings goals, total saved so far vs. target savings, average savings rate, and latest budget status (`SURPLUS`, `BALANCED`, `DEFICIT`, or `NONE`).
- **Budget Planner (`/api/budget/**`)**: Server-side budget calculation, surplus/balanced/deficit status analysis, and full CRUD (`POST` save, `GET` list, `PUT` edit/update, `DELETE` remove) scoped per user.
- **Savings Goal Planner (`/api/savings/**`)**: Months-to-goal and completion date estimation, saved goals management, and incremental deposit tracking (`PATCH /api/savings/goals/{id}/contribute`) with live progress and timeline recalculation.
- **Financial Calculators (`/api/calculators/**`)**:
  - **EMI Calculator**: Monthly installment, total payment, and total interest.
  - **Simple Interest**: Interest earned and accumulated total.
  - **Compound Interest**: Configurable compounding frequencies (Annually, Semi-Annually, Quarterly, Monthly).
  - **50-30-20 Split**: Monthly net income breakdown into Needs, Wants, and Savings.
- **Contact Form (`/api/contact`)**: Reusable React form component with client + server-side Jakarta Bean Validation and MySQL persistence.
- **OpenAPI / Swagger UI**: Interactive API documentation at `/swagger-ui.html`.

## Tech Stack

- **Frontend (`frontend/`)**: React 18, Vite 5, React Router v6, Bootstrap 5.3, Bootstrap Icons, `Intl.NumberFormat`, Fetch API (`credentials: 'include'`)
- **Backend (`src/`)**: Java 21, Spring Boot 3.3.5 (Spring Web, Bean Validation, Spring Data JPA, Spring Security), Springdoc OpenAPI (`2.6.0`)
- **Database**: MySQL 8.0 (default) + H2 (`dev` file-based profile and `test` in-memory profile)

## Prerequisites

- **Java JDK 21+**
- **Maven** (or Maven Wrapper)
- **Node.js 18+ & npm**
- **MySQL 8.0** running locally on port `3306` *(optional if using the `dev` H2 profile)*

## Running Locally

### 1. Start the Spring Boot Backend (`http://localhost:8080`)

Option A — **MySQL 8.0 (Default Profile)**  
The backend automatically creates the `financewise` database if missing. Configure credentials via environment variables (defaults to `root` / `root`):

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
mvn spring-boot:run
```

Option B — **Local File-Based H2 (`dev` Profile, no MySQL setup required)**

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Verify backend & API docs:
- API Health / Session check: `http://localhost:8080/api/auth/me`
- Swagger UI: `http://localhost:8080/swagger-ui.html`

### 2. Start the React Vite Frontend (`http://localhost:5173`)

1. Copy `frontend/.env.example` to `frontend/.env` (already configured for `http://localhost:8080`):

   ```powershell
   Copy-Item frontend\.env.example frontend\.env
   ```

2. Install dependencies and start the Vite dev server:

   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

3. Open **`http://localhost:5173`** in your browser.

## Testing & Production Build

- **Backend Integration Tests** (uses H2 in-memory `test` profile; no MySQL needed):

  ```powershell
  mvn test
  ```

- **Frontend Production Bundle**:

  ```powershell
  cd frontend
  npm run build
  ```

## Project Structure

```text
financewiseproject/
├── frontend/                   # React + Vite + React Router + Bootstrap 5 SPA
│   ├── public/images/          # Static brand assets
│   ├── src/
│   │   ├── api/                # Centralized apiClient (credentials: 'include')
│   │   ├── components/         # Navbar, Footer, ProtectedRoute, ContactForm
│   │   ├── context/            # AuthContext, CurrencyContext
│   │   ├── pages/              # Home, Dashboard, BudgetPlanner, SavingsPlanner, Calculators, Contact, Login, Register
│   │   └── styles/             # Custom & responsive dark/light mode CSS
│   ├── .env.example
│   ├── package.json
│   └── vite.config.js
├── src/                        # Java 21 / Spring Boot 3.3.5 Backend & MockMvc Integration Tests
├── pom.xml
└── README.md
```

## API Endpoints Overview

| Area | Method & Path | Auth Required | Description |
| :--- | :--- | :--- | :--- |
| Auth | `POST /api/auth/register` | No | Create user account & start session |
| Auth | `POST /api/auth/login` | No | Authenticate user & start session |
| Auth | `POST /api/auth/logout` | No | Sign out & invalidate session |
| Auth | `GET /api/auth/me` | No | Get current session user profile |
| Auth | `PATCH /api/auth/currency` | Yes | Save user preferred currency |
| Dashboard | `GET /api/dashboard/summary` | Yes | Aggregated user budget & savings metrics |
| Budget | `POST /api/budget/calculate` | No | Stateless budget calculation |
| Budget | `POST /api/budget/plans` | Yes | Calculate & save a budget plan |
| Budget | `GET /api/budget/plans` | Yes | List user's saved budget plans |
| Budget | `PUT /api/budget/plans/{id}` | Yes | Update & recalculate a saved budget plan |
| Budget | `DELETE /api/budget/plans/{id}` | Yes | Delete a saved budget plan |
| Savings | `POST /api/savings/calculate` | No | Stateless savings timeline calculation |
| Savings | `POST /api/savings/goals` | Yes | Calculate & save a savings goal |
| Savings | `GET /api/savings/goals` | Yes | List user's saved savings goals |
| Savings | `PATCH /api/savings/goals/{id}/contribute` | Yes | Log deposit & recalculate goal progress/timeline |
| Savings | `DELETE /api/savings/goals/{id}` | Yes | Delete a saved savings goal |
| Calculators | `POST /api/calculators/emi` | No | Calculate loan EMI |
| Calculators | `POST /api/calculators/simple-interest` | No | Calculate simple interest |
| Calculators | `POST /api/calculators/compound-interest` | No | Calculate compound interest |
| Calculators | `POST /api/calculators/budget-split` | No | Calculate 50-30-20 income split |
| Contact | `POST /api/contact` | No | Validate & store contact inquiry |
