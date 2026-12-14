# Stack tecnológico y arquitectura

El stack es el estándar de las búsquedas de Backend Java Jr. Cada elección tiene una razón que se puede defender en una entrevista.

| Tecnología | Uso | Por qué |
| --- | --- | --- |
| Java 21 (LTS) | Lenguaje | Versión con soporte de largo plazo |
| Spring Boot (Web, Data JPA, Validation, Security) | Framework | Es el framework más pedido en las ofertas de backend Java |
| PostgreSQL | Base de datos | Relacional, gratuita y con constraints `UNIQUE` y `CHECK` para las reglas de integridad |
| Flyway | Migraciones | El esquema queda versionado en el repo junto al código |
| JWT (jjwt) | Autenticación | API sin estado, simple de probar desde Swagger UI |
| springdoc-openapi | Documentación | Genera Swagger UI desde los controllers |
| JUnit 5 y Mockito | Tests unitarios | Para los services y las reglas de puntaje |
| Testcontainers | Tests de integración | Prueba repositorios y endpoints contra un PostgreSQL real |
| JaCoCo | Cobertura | Hace fallar el build si no se cumple RNF05 |
| Docker Compose | Entorno local | API y base de datos con un comando |
| GitHub Actions | CI | Corre el build, los tests y la cobertura en cada pull request |
| Render o Railway | Deploy | Tienen plan gratuito y soportan Docker |

Versión exacta de Spring Boot: la última estable que ofrezca Spring Initializr al crear el proyecto.

## Arquitectura en capas

La petición entra por el controller, la lógica vive en el service y el acceso a datos en el repository. La clasificación del acierto y el cálculo de puntaje son funciones puras sin dependencias de Spring, para testearlas al 100% sin levantar contexto.

```text
src/main/java/com/chiaramadera/manoamano
├── config/        Seguridad, OpenAPI, CORS, administrador inicial
├── security/      Filtro JWT, servicio de tokens
├── controller/    Endpoints REST
├── service/       Lógica de negocio y reglas
├── scoring/       Clasificación del acierto y cálculo de puntaje (código puro)
├── repository/    Interfaces Spring Data JPA
├── model/         Entidades JPA y enums
├── dto/           Request y response por recurso
├── validation/    Restricciones de Bean Validation propias, como la regla de contraseñas
├── mapper/        Entidad ↔ DTO
├── exception/     Excepciones propias y @RestControllerAdvice
└── scheduler/     Paso de partidos a EN_JUEGO (@Scheduled)
```

## Configuración

Todo lo sensible se configura por variables de entorno (RNF03):

| Variable | Uso |
| --- | --- |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión a PostgreSQL |
| `JWT_SECRET` | Firma de los tokens: Base64 de al menos 32 bytes, generado con `openssl rand -base64 32` |
| `JWT_EXPIRATION` | Duración del token en ISO 8601, en segundos enteros; por defecto `PT2H` |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Administrador inicial |

**Administrador inicial:** al arrancar, antes de que el servidor web acepte pedidos, la aplicación crea el usuario ADMIN con `ADMIN_EMAIL` y `ADMIN_PASSWORD` si todavía no existe; si existe como ADMIN, no lo modifica. Si una variable falta, la contraseña no cumple la regla del registro o el email pertenece a una cuenta que no es ADMIN, la aplicación no arranca (D12). No se usa un seed de Flyway, para no versionar una contraseña ni su hash en el repositorio.

## Ranking

El ranking se calcula con una sola query agregada en PostgreSQL: une los miembros con sus pronósticos de partidos finalizados y aplica las reglas del grupo con `SUM(CASE ...)`. No se cargan entidades en memoria, y así se cumple RNF09.

## Scheduler

El scheduler pasa a EN_JUEGO los partidos PROGRAMADOS cuya hora de inicio ya pasó. Es informativo: el cierre de pronósticos depende de la hora de inicio (RN05), no del estado, así que un retraso del scheduler nunca deja pronosticar un partido empezado.
