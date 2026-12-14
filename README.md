# FinanceWise - Personal Finance Guide (Spring Boot + MySQL)

FinanceWise is a full-stack personal finance web portal powered by a **Java Spring Boot** backend, **MySQL 8** persistence, **Spring Security** session authentication, and a **Bootstrap 5** frontend.

## Features

- **User Authentication**: Registration, Sign In, Sign Out, BCrypt password hashing, and per-user currency preference (`USD`, `EUR`, `GBP`, `INR`).
- **Budget Planner (`/api/budget/**`)**: Server-side budget calculation, surplus/balanced/deficit analysis, and saved monthly budget history per user.
- **Savings Goal Planner (`/api/savings/**`)**: Months-to-goal and completion date estimation with saved goals history per user.
- **Financial Calculators (`/api/calculators/**`)**:
  - **EMI Calculator**: Monthly repayment, total payment, and total interest.
  - **Simple Interest**: Interest earned and accumulated total.
  - **Compound Interest**: Configurable compounding frequencies (Annually, Semi-Annually, Quarterly, Monthly).
  - **50-30-20 Split**: Monthly net income breakdown into Needs, Wants, and Savings.
- **Contact Form (`/api/contact`)**: Client + server-side Bean Validation with MySQL persistence.

## Tech Stack

- **Backend**: Java 21+, Spring Boot 3.3.5 (Web, Validation, Spring Data JPA, Spring Security)
- **Database**: MySQL 8.0 (plus H2 in-memory for automated tests)
- **Frontend**: HTML5, CSS3, Bootstrap 5, Bootstrap Icons, Vanilla JavaScript (`fetch`)

## Prerequisites

- **Java JDK 21+** (tested with JDK 26)
- **MySQL 8.0** running locally on port `3306`
- **Maven** (or Maven Wrapper / IDE Maven runner)

## Configuration & Running Locally

1. Ensure MySQL 8.0 is running. The application automatically creates the `financewise` database if it does not exist.
2. Configure your MySQL username and password via environment variables (defaults are `root` / `root`):

   ```powershell
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="your_mysql_password"
   ```

   *(You can also edit `src/main/resources/application.properties` directly.)*

3. Build and run the Spring Boot application:

   ```powershell
   mvn spring-boot:run
   ```

   Or, to run with the local file-based H2 `dev` profile (no MySQL password required):

   ```powershell
   java -jar target\financewise-backend-1.0.0.jar --spring.profiles.active=dev
   ```

4. Open `http://localhost:8080` in your browser.

## Running Automated Tests

The test suite uses an in-memory H2 database (`test` profile) so no running MySQL instance is required:

```powershell
mvn test
```

## API Endpoints Overview

| Area | Method & Path | Auth Required | Description |
| :--- | :--- | :--- | :--- |
| Auth | `POST /api/auth/register` | No | Create user account & start session |
| Auth | `POST /api/auth/login` | No | Authenticate user & start session |
| Auth | `POST /api/auth/logout` | No | Sign out & invalidate session |
| Auth | `GET /api/auth/me` | No | Get current session user profile |
| Auth | `PATCH /api/auth/currency` | Yes | Save user preferred currency |
| Budget | `POST /api/budget/calculate` | No | Calculate budget summary |
| Budget | `POST /api/budget/plans` | Yes | Calculate & save a budget plan |
| Budget | `GET /api/budget/plans` | Yes | List user's saved budget plans |
| Budget | `DELETE /api/budget/plans/{id}` | Yes | Delete a saved budget plan |
| Savings | `POST /api/savings/calculate` | No | Calculate savings timeline |
| Savings | `POST /api/savings/goals` | Yes | Calculate & save a savings goal |
| Savings | `GET /api/savings/goals` | Yes | List user's saved savings goals |
| Savings | `DELETE /api/savings/goals/{id}` | Yes | Delete a saved savings goal |
| Calculators | `POST /api/calculators/emi` | No | Calculate loan EMI |
| Calculators | `POST /api/calculators/simple-interest` | No | Calculate simple interest |
| Calculators | `POST /api/calculators/compound-interest` | No | Calculate compound interest |
| Calculators | `POST /api/calculators/budget-split` | No | Calculate 50-30-20 income split |
| Contact | `POST /api/contact` | No | Validate & store contact inquiry |
