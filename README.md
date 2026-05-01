# Inventory Management API

API REST para Sistema de Gestión de Inventario y Ventas — Spring Boot 3 + Java 21 + MySQL.

## Requisitos

- Java 21
- Maven 3.9+
- MySQL 8.0 (o Docker)

---

## Configuración y ejecución

### 1. Opción A: Ejecución local con MySQL instalado

```bash
# Crear la base de datos (si no existe)
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS inventory_db;"

# Editar credenciales si es necesario
vim src/main/resources/application.properties

# Compilar y ejecutar
mvn spring-boot:run
```

### 2. Opción B: Docker Compose (recomendado)

```bash
# Levanta MySQL + la aplicación
docker-compose up --build
```

La aplicación queda disponible en `http://localhost:8080`.

---

## Ejecutar pruebas

```bash
# Todas las pruebas (usa H2 en memoria, no requiere MySQL)
mvn test

# Solo pruebas unitarias
mvn test -Dtest="**/unit/**"

# Solo pruebas de integración
mvn test -Dtest="**/integration/**"
```

---

## Documentación de la API

Con la app corriendo, acceder a:

- **Swagger UI**: http://localhost:8080/swagger-ui.html
- **OpenAPI JSON**: http://localhost:8080/api-docs

---

## Autenticación

Los endpoints de escritura requieren JWT. Credenciales de demo:

```
usuario: admin
contraseña: admin123
```

**Paso 1 — Obtener token:**
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

**Paso 2 — Usar el token:**
```bash
curl -X POST http://localhost:8080/api/ventas \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"items":[{"productoId":1,"cantidad":2}]}'
```

---

## Endpoints principales

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| POST | /api/auth/login | No | Obtener JWT |
| GET | /api/productos | No | Listar con paginación y filtros |
| GET | /api/productos/{id} | No | Obtener producto |
| POST | /api/productos | Sí | Crear producto |
| PUT | /api/productos/{id} | Sí | Actualizar producto |
| DELETE | /api/productos/{id} | Sí | Eliminar producto |
| GET | /api/categorias | No | Listar categorías |
| POST | /api/categorias | Sí | Crear categoría |
| POST | /api/ventas | Sí | Registrar venta |

### Filtros en GET /api/productos

```
GET /api/productos?nombre=laptop&precioMin=500&precioMax=2000&categoriaId=1&page=0&size=10&sort=nombre
```

---

## Estrategia de concurrencia (Optimistic Locking)

Se utilizó **Optimistic Locking** mediante el campo `version` (`@Version`) en la entidad `Producto`.

**¿Cómo funciona?**

1. Al leer un producto, JPA trae el valor actual del campo `version` (ej: `version = 3`).
2. Al actualizar el stock, Hibernate genera automáticamente:
   ```sql
   UPDATE productos
   SET stock_actual = ?, version = 4
   WHERE id = ? AND version = 3
   ```
3. Si dos transacciones leen `version = 3` simultáneamente y ambas intentan actualizar:
   - La primera transacción actualiza exitosamente → `version` pasa a `4`.
   - La segunda transacción ejecuta su UPDATE con `WHERE version = 3` → afecta **0 filas**.
   - Hibernate detecta 0 filas afectadas y lanza `OptimisticLockException`.
   - Spring hace **rollback** automático de toda la transacción.
4. El `GlobalExceptionHandler` captura la excepción y retorna HTTP 409 Conflict.

**¿Por qué Optimistic y no Pessimistic?**

- **Pessimistic Locking** (`SELECT FOR UPDATE`) bloquea las filas en BD, reduciendo el throughput.
- **Optimistic Locking** asume que los conflictos son poco frecuentes y solo actúa cuando realmente ocurren.
- Es la estrategia recomendada para sistemas de alta concurrencia con baja tasa de conflictos.

---

## Estructura del proyecto

```
src/main/java/com/inventory/api/
├── config/          # SecurityConfig, OpenApiConfig
├── controller/      # ProductoController, CategoriaController, VentaController, AuthController
├── dto/
│   ├── request/     # ProductoRequest, VentaRequest, AuthRequest
│   └── response/    # ProductoResponse, VentaResponse, AuthResponse
├── entity/          # Producto, Categoria, Venta, DetalleVenta
├── exception/       # GlobalExceptionHandler, excepciones personalizadas
├── repository/      # Repositorios JPA + ProductoSpecification
├── security/        # JwtService, JwtAuthenticationFilter
└── service/
    └── impl/        # ProductoServiceImpl, VentaService
```
