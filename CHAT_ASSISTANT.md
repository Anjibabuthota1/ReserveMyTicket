# ReserveMyTicket Chat Assistant

This document explains how the AI chat assistant works in ReserveMyTicket.

## Overview

The chat assistant is a booking-aware assistant available from the React frontend. It can answer questions about:

- Available movies
- Movie genres
- Theatres
- Show times
- Ticket prices
- Seat availability
- The authenticated user's recent bookings

The assistant cannot create bookings or payments. It directs users to the normal booking interface.

## Components

The chat feature uses these main components:

| Component | Responsibility |
|---|---|
| `frontend/src/main.jsx` | Opens the chat drawer, sends messages, loads history, clears history, and displays responses |
| `ChatController` | Authenticates chat requests and exposes the chat and history endpoints |
| `ChatService` | Validates messages, stores history, parses the final response, and creates the API result |
| `LlmChatClient` | Creates the LangChain4j chat model and runs the LangChain4j agent-service tool loop |
| `TicketBookingTools` | Defines the Java methods that LangChain4j can call |
| `ChatRepository` | Reads and writes chat conversations and executes application-data queries |
| `ChatProperties` | Reads provider configuration from environment variables or `backend/.env` |
| `DatabaseConfig` | Provides MySQL database connections |

## Request Flow

When a user sends a message:

1. The React frontend sends a `POST` request to `/api/chat`.
2. The request includes the bearer token:

   ```http
   Authorization: Bearer <token>
   ```

3. `ChatController` validates authentication through `BookingService`.
4. `ChatService` checks that the message is not empty and is no longer than 500 characters.
5. The user's message is stored in the MySQL chat history.
6. The service adds the system instructions and up to the last 12 conversation entries to the provider request.
7. LangChain4j decides whether to answer directly or call an approved application tool.
8. LangChain4j invokes the matching Java method in `TicketBookingTools`.
9. The tool executes a MySQL query through `ChatRepository`.
10. LangChain4j sends the tool result back to the provider and generates a final response.
11. The assistant answer is stored in chat history.
12. The frontend displays the answer and suggested follow-up questions.

The frontend expects this response shape:

```json
{
  "answer": "The assistant response",
  "suggestions": ["List movies", "List theatres", "Show my bookings"],
  "type": "ASSISTANT"
}
```

## Approved Tools

LangChain4j exposes only the Java methods annotated with `@Tool` in `TicketBookingTools`.

| Tool | Purpose |
|---|---|
| `list_movies` | List stored movies |
| `find_movies` | Search for a movie by title or partial title |
| `movies_by_genre` | Find movies in a genre |
| `list_theatres` | List theatres |
| `get_movie_shows` | Get show times for a movie |
| `get_ticket_prices` | Get balcony, premium, and normal prices |
| `get_seat_availability` | Get seat totals and availability |
| `get_user_bookings` | Get the authenticated user's recent bookings |

Unapproved tool names are ignored. The backend does not trust the provider as a source of truth for application data; factual answers must come from MySQL through approved tools.

## Conversation History

The history endpoints are:

- `GET /api/chat/history` loads chat history.
- `DELETE /api/chat/history` clears chat history.

Every request is authenticated, and history is associated with the logged-in user ID. The chat context sent to the provider contains only the last 12 stored entries.

## AI Provider

`LlmChatClient` uses the LangChain4j OpenAI-compatible chat model. The provider and model are configured through `backend/.env`:

```env
CHAT_API_URL=https://api.groq.com/openai/v1/chat/completions
CHAT_API_KEY=your_api_key
CHAT_MODEL=openai/gpt-oss-20b
```

System environment variables override values in `.env`.

The provider request includes:

- The configured model
- System instructions
- Recent chat history
- The current user message
- Approved tool definitions
- `tool_choice=auto`
- Low temperature for more predictable responses

## Safety and Data Rules

The assistant instructions require it to:

- Use approved tools for factual application data
- Never invent movies, theatres, show times, seat counts, prices, or bookings
- Return only the authenticated user's own booking history
- Avoid creating bookings or payments
- Return an answer, suggestions, and type in JSON

The provider API key stays in the backend environment. It is not sent to or stored in the React frontend.

## Tool Execution

LangChain4j converts annotated Java tool methods into provider-compatible tool definitions and performs the tool-call loop. Tool parameters are validated by LangChain4j before Java methods execute.

## Error Handling

Provider and request failures are converted into API errors:

- Missing API key: HTTP 503
- Provider rejects the request: HTTP 502
- Provider is unavailable: HTTP 502
- Invalid or missing message: HTTP 400
- Provider response is invalid: HTTP 502
- Authentication fails: HTTP 401

Free-provider accounts may also enforce request, token, or daily limits. A provider rate limit may appear as HTTP 429 or `Too Many Requests`.

## Starting the Assistant

Configure the environment file and start MySQL:

```env
DB_NAME=reserve_my_ticket
DB_USERNAME=root
DB_PASSWORD=your_mysql_password

CHAT_API_URL=https://api.groq.com/openai/v1/chat/completions
CHAT_API_KEY=your_api_key
CHAT_MODEL=openai/gpt-oss-20b
```

Start the backend:

```powershell
cd backend
..\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run
```

Start the frontend in a separate terminal:

```powershell
cd frontend
npm.cmd run dev
```

Open:

```text
http://localhost:5173
```

## Troubleshooting

### Chat is not configured

Set `CHAT_API_KEY` in `backend/.env`, then restart the backend.

### Model not found

The configured model may have changed or may not be enabled for the account. Use a model returned by the provider's model list and update `CHAT_MODEL`.

### Tool call validation failed

Try a provider/model known to support function calling. The backend will attempt one retry without tools, but this fallback cannot access live MySQL data.

### CORS errors

The frontend uses `http://localhost:5173`. The backend CORS configuration must allow that origin, required headers such as `Authorization`, and methods including `OPTIONS` and `DELETE`.

### Rate limit errors

Wait and retry later. Check provider usage and model-specific limits in the provider dashboard. Avoid sending repeated requests rapidly.
