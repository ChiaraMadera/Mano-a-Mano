# Mano a Mano

API REST para jugar al prode del fútbol argentino en grupos privados, con reglas de puntaje propias por grupo.
Cubre la Liga Profesional, la Copa Argentina, la Copa Libertadores y la Copa Sudamericana.

> **Estado:** en desarrollo. Están listos el registro, el login con JWT y el administrador inicial; las demás funcionalidades se suman por etapas. La documentación está en [`docs/`](docs/README.md).

## Demo

Pendiente: link al deploy y a Swagger UI.

## Funcionalidades principales

- Registro e inicio de sesión con JWT.
- Grupos privados con código de invitación y reglas de puntaje propias.
- Pronósticos que se cierran al inicio de cada partido, con comodín opcional.
- Cálculo automático del acierto, incluidos los partidos que se definen por penales.
- Ranking por grupo.

## Stack tecnológico

Java 21, Spring Boot, PostgreSQL, Flyway, JWT, Testcontainers, Docker Compose y GitHub Actions. Detalle en [docs/stack.md](docs/stack.md).

## Arquitectura y modelo de datos

Arquitectura en capas. Ver [docs/stack.md](docs/stack.md) y [docs/modelo-de-datos.md](docs/modelo-de-datos.md).

## Cómo correrlo localmente

Requisitos: Docker con Docker Compose.

1. Creá un archivo `.env` en la raíz con estas variables (nunca se commitea):

   ```properties
   DB_NAME=manoamano
   DB_USER=manoamano
   DB_PASSWORD=cambiar-esto
   DB_URL=jdbc:postgresql://localhost:5432/manoamano
   JWT_SECRET=generar-con-openssl-rand-base64-32
   JWT_EXPIRATION=PT2H
   ADMIN_EMAIL=admin@manoamano.local
   ADMIN_PASSWORD=cambiar-esto
   ```

   Los valores de ejemplo de `JWT_SECRET` y `ADMIN_PASSWORD` no son válidos a propósito: hasta que los cambies, la API no arranca y el error dice qué variable corregir.

   - `JWT_SECRET`: Base64 de al menos 32 bytes. Generalo con `openssl rand -base64 32`.
   - `ADMIN_PASSWORD`: la misma regla que el registro, entre 8 y 72 caracteres, con al menos una letra y un número, y como máximo 72 bytes. Al arrancar se crea el usuario ADMIN con `ADMIN_EMAIL` y esta contraseña; si ya existe, no se modifica.

   `DB_URL` se usa para correr la API desde el IDE; dentro de Compose se reemplaza por el host `db`. Postgres se publica solo en `127.0.0.1`, así que es accesible desde tu máquina pero no desde la red. Si el puerto 5432 ya está ocupado en tu máquina, agregá `DB_PORT=5434` (o el que tengas libre) y usá ese puerto en `DB_URL`.

2. Levantá la API y la base:

   ```bash
   docker compose up --build
   ```

3. Abrí Swagger UI en <http://localhost:8080/api/v1/swagger-ui/index.html>.

### Probar el login con `curl`

```bash
# Registrarse: 201 con el usuario creado
curl -i -X POST http://localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"nombre": "Ana", "email": "ana@mail.com", "password": "secreta123"}'

# Iniciar sesión y guardar el token (usa jq)
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email": "ana@mail.com", "password": "secreta123"}' | jq -r .token)

# Llamar a una ruta protegida con el token
curl -i http://localhost:8080/api/v1/grupos -H "Authorization: Bearer $TOKEN"
```

Sin el header `Authorization`, la última llamada responde `401 NO_AUTENTICADO`. Con el token pasa la autenticación; mientras no exista el endpoint de grupos, responde `404`.

## Endpoints principales

Ver [docs/api.md](docs/api.md).

## Tests

```bash
./mvnw verify
```

Corre los tests unitarios y de integración. Los de integración usan Testcontainers, así que necesitan Docker. El reporte de cobertura queda en `target/site/jacoco/index.html`.

## Decisiones técnicas y próximos pasos

Ver [docs/decisiones.md](docs/decisiones.md).

## Autora

Chiara Madera.
