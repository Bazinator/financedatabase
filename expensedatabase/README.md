# Expense Reporting Microservice

Google Sheets is the editable expense source and Postgres is the reporting store. The same image runs as a REST API or as short-lived CLI tasks suitable for local automation and Railway cron services.

## Local proof of concept

Create `.env` from `.env.example`, provide Google credentials, and share the spreadsheet with the service-account email. The sync process adds an `Expense ID` header in column `G` and fills blank IDs.

```powershell
docker compose up -d postgres
docker compose run --rm app sync
docker compose run --rm app budget put-defaults --file config/goals.example.json
docker compose run --rm app report
docker compose run --rm app send-weekly-report
docker compose up -d app
```

The REST API is available on port `8080`. Pass `Authorization: Bearer <APP_BEARER_TOKEN>` for `/api/**`. Readiness is public at `/actuator/health/readiness`.

## Commands

```text
serve
sync [--if-due nightly]
report [--as-of YYYY-MM-DD]
send-weekly-report [--as-of YYYY-MM-DD] [--if-due]
budget put-defaults --file goals.json
budget put-overrides --month YYYY-MM --file goals.json
budget show --month YYYY-MM
```

CLI commands print JSON. Sync exits `2` when rows were rejected, `1` on failure, and `0` otherwise.

## Railway

Deploy the image as a persistent `expense-api` service with command `serve`. Reuse it for cron services with `sync --if-due nightly` and `send-weekly-report --if-due`. Set the API healthcheck path to `/actuator/health/readiness`, use Railway Postgres reference variables, and store `GOOGLE_SERVICE_ACCOUNT_JSON_BASE64` as a secret.
