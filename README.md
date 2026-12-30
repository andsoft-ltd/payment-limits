# payment-limits

REST API that checks and reserves an account's daily spending limit before a payment goes ahead.

Java 25, Spring Boot 4, PostgreSQL, Flyway, Docker, Kubernetes, Testcontainers.

## Run locally

```bash
cp .env.example .env          # set DB_PASSWORD
docker compose up -d          # PostgreSQL on localhost:5434
./mvnw spring-boot:run        # API on http://localhost:8085
```

To run the API in Docker as well: `docker compose --profile app up -d --build`

## Run on Kubernetes (Docker Desktop)

```bash
docker compose up -d
docker build -t payment-limits:1.0.0 .
kubectl create secret generic payment-limits-db \
  --from-literal=DB_USERNAME=limits --from-literal=DB_PASSWORD='<password from .env>'
kubectl apply -f k8s/
kubectl rollout status deployment/payment-limits
kubectl port-forward service/payment-limits 8085:8085
```

## Endpoints

| Method | Path | Success | Errors |
|---|---|---|---|
| PUT | `/api/v1/limits/{accountId}` | 200 | 400 |
| GET | `/api/v1/limits/{accountId}` | 200 | 400, 404 |
| POST | `/api/v1/reservations` | 201, or 200 for a repeat | 400, 404, 409, 422 |
| POST | `/api/v1/reservations/{id}/release` | 200 | 400, 404 |

## Tests

```bash
./mvnw test      # unit tests
./mvnw verify    # unit and integration tests, needs Docker running
```

Postman: import `postman/payment-limits.postman_collection.json` and run the collection in order.
