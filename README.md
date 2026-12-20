# ReserveMyTicket

ReserveMyTicket is a full-stack movie ticket booking application.

- Frontend: React and Vite
- Backend: Java 21 and Spring Boot 3
- Database: MySQL 8
- Database access: JDBC
- Authentication: PBKDF2 password hashing and HMAC-signed session tokens

## Features

- User registration and login
- Movie search and genre filtering
- Movie details and available shows
- Theatre and show-time selection
- Available, selected, and booked seat states
- Booking and payment selection
- Booking history
- Automatic database table creation and sample data seeding
- LangChain4j tool-based chat assistant for movies, theatres, shows, seats, prices, and bookings

## Project structure

```text
TicketBookingWeb/
├── backend/
│   ├── src/main/java/com/reservemyticket/
│   │   ├── config/
│   │   ├── controller/
│   │   ├── exception/
│   │   ├── model/
│   │   ├── repository/
│   │   ├── security/
│   │   ├── service/
│   │   └── util/
│   ├── src/main/resources/
│   └── pom.xml
├── database/
│   └── schema.sql
└── frontend/
    ├── src/
    ├── index.html
    └── package.json
```

## Prerequisites

Install or verify:

- JDK 21 or later
- MySQL 8
- Node.js and npm

The repository includes a bundled Maven distribution, so a separate Maven
installation is not required.

## Database setup

Open MySQL Workbench and run:

```text
database/schema.sql
```

This creates the `reserve_my_ticket` database and its tables.

On startup, the Spring application also creates missing tables and inserts
sample theatres, movies, shows, and seats.

## Backend configuration

From the `backend` directory, copy the example environment file when needed:

```powershell
Copy-Item .env.example .env
```

Update `backend/.env`:

```env
DB_NAME=reserve_my_ticket
DB_USERNAME=root
DB_PASSWORD=your_mysql_password
DB_URL=
```

Supported environment variables:

| Variable | Description | Default |
|---|---|---|
| `DB_NAME` | MySQL database name | `reserve_my_ticket` |
| `DB_USERNAME` | MySQL username | `root` |
| `DB_PASSWORD` | MySQL password | `admin` |
| `DB_URL` | Optional complete JDBC URL | `jdbc:mysql://localhost:3306/reserve_my_ticket?...` |
| `JWT_SECRET` | HMAC session signing secret | Development-only key |
| `SERVER_PORT` | Spring Boot server port | `8080` |
| `CHAT_API_URL` | OpenAI-compatible chat completions URL | `https://api.openai.com/v1/chat/completions` |
| `CHAT_API_KEY` | Server-side LLM API key | Required for chat |
| `CHAT_MODEL` | Chat completion model | `gpt-4o-mini` |
| `SESSION_TTL_MINUTES` | Logged-in session lifetime | `30` |

System environment variables override matching `.env` values.
Do not commit a real `backend/.env` file.

## Run the backend

Open a PowerShell terminal in the `TicketBookingWeb` folder:

```powershell
cd backend
..\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run
```

The Spring Boot API runs at:

```text
http://localhost:8080
```

Build the backend without starting it:

```powershell
..\apache-maven-3.9.11\bin\mvn.cmd clean package
```

## Run the frontend

Open a second PowerShell terminal in the `TicketBookingWeb` folder:

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Open:

```text
http://localhost:5173
```

## API endpoints

All endpoints use JSON request and response bodies.

| Method | Endpoint | Authentication |
|---|---|---|
| `POST` | `/api/auth/register` | Not required |
| `POST` | `/api/auth/login` | Not required |
| `GET` | `/api/movies` | Not required |
| `GET` | `/api/movies/{id}` | Not required |
| `GET` | `/api/movies/{id}/shows` | Not required |
| `GET` | `/api/shows/{id}/seats` | Not required |
| `POST` | `/api/bookings` | Bearer token required |
| `GET` | `/api/bookings` | Bearer token required |
| `POST` | `/api/chat` | Bearer token required |
| `GET` | `/api/chat/history` | Bearer token required |
| `DELETE` | `/api/chat/history` | Bearer token required |

For protected endpoints, send:

```http
Authorization: Bearer <token>
```

## Stop the servers

Press `Ctrl+C` in the backend and frontend terminals.
