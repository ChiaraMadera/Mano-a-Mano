# Mano a Mano

API REST para jugar al prode del fútbol argentino en grupos privados, con reglas de puntaje propias por grupo.
Cubre la Liga Profesional, la Copa Argentina, la Copa Libertadores y la Copa Sudamericana.

> **Estado:** en diseño. La documentación está en [`docs/`](docs/README.md); el código todavía no empezó.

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

Pendiente: `docker compose up`.

## Endpoints principales

Ver [docs/api.md](docs/api.md).

## Tests

Pendiente.

## Decisiones técnicas y próximos pasos

Ver [docs/decisiones.md](docs/decisiones.md).

## Autora

Chiara Madera.
