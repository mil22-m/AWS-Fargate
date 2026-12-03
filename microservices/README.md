# Microservicios Multilenguaje con SQLite y Docker Compose
## Servicios y puertos
- **users-api** (Python / FastAPI): `http://localhost:8000` -> volumen `microservices_users-data` (`/data/users.db`)
- **auth-api** (Java / Javalin): `http://localhost:8001` -> volumen `microservices_auth-data` (`/data/auth.db`)
- **orders-api** (Go): `http://localhost:8002` -> volumen `microservices_orders-data` (`/data/orders.db`)
- **products-api** (JavaScript / Node / Express): `http://localhost:8003` -> volumen `microservices_products-data` (`/data/products.db`)

## Levantar y detener
```bash
docker compose up --build -d
docker compose ps
docker compose logs -f
docker compose down