# Modelo de datos

El modelo tiene seis entidades. Pronóstico es el centro: une a un usuario con un partido y guarda su acierto. Las reglas de puntaje viven en Grupo.

```mermaid
erDiagram
    USUARIO ||--o{ MIEMBRO_GRUPO : "pertenece"
    GRUPO ||--o{ MIEMBRO_GRUPO : "tiene"
    USUARIO ||--o{ GRUPO : "crea"
    COMPETENCIA ||--o{ GRUPO : "se juega en"
    COMPETENCIA ||--o{ PARTIDO : "tiene"
    USUARIO ||--o{ PRONOSTICO : "carga"
    PARTIDO ||--o{ PRONOSTICO : "recibe"

    USUARIO {
        bigint id PK
        varchar nombre
        varchar email UK
        varchar password_hash
        varchar rol "USER | ADMIN"
        timestamptz creado_en
    }
    COMPETENCIA {
        bigint id PK
        varchar nombre UK
        boolean activa
    }
    PARTIDO {
        bigint id PK
        bigint competencia_id FK
        varchar ronda "Fecha 5, Octavos de final"
        varchar equipo_local
        varchar equipo_visitante
        timestamptz inicio "UTC"
        varchar estado "PROGRAMADO | EN_JUEGO | FINALIZADO"
        boolean define_por_penales
        int goles_local "null hasta el resultado"
        int goles_visitante "null hasta el resultado"
        varchar ganador_penales "LOCAL | VISITANTE | null"
    }
    GRUPO {
        bigint id PK
        varchar nombre
        bigint competencia_id FK
        bigint creador_id FK
        char codigo_invitacion UK "8 caracteres"
        int puntos_exacto "1 a 10, por defecto 3"
        int puntos_ganador "0 a puntos_exacto, por defecto 1"
        boolean comodin_habilitado
        timestamptz creado_en
    }
    MIEMBRO_GRUPO {
        bigint id PK
        bigint grupo_id FK
        bigint usuario_id FK
        timestamptz unido_en
    }
    PRONOSTICO {
        bigint id PK
        bigint usuario_id FK
        bigint partido_id FK
        int goles_local
        int goles_visitante
        varchar ganador_penales "LOCAL | VISITANTE | null"
        boolean comodin
        varchar acierto "EXACTO | GANADOR | ERRADO | null"
        timestamptz actualizado_en
    }
```

## Relaciones

- Un usuario pertenece a muchos grupos a través de MiembroGrupo, y cada grupo es de una sola competencia.
- El pronóstico guarda el acierto, no los puntos. Así, el mismo pronóstico vale distinto en cada grupo según sus reglas (RN07).
- `acierto` es `null` hasta que el partido finaliza.
- Los equipos son texto libre en el MVP. Una entidad Equipo queda para una próxima versión.

## Enums

| Enum | Valores |
| --- | --- |
| Rol | USER, ADMIN |
| EstadoPartido | PROGRAMADO, EN_JUEGO, FINALIZADO |
| Acierto | EXACTO, GANADOR, ERRADO |
| Lado | LOCAL, VISITANTE |

## Constraints en la base

Las reglas de unicidad e integridad se garantizan en PostgreSQL además del service (RNF08). Así se cubren también los pedidos concurrentes.

| Tabla | Constraint | Regla |
| --- | --- | --- |
| usuario | `UNIQUE (email)` | HU01 |
| grupo | `UNIQUE (codigo_invitacion)` | RN10 |
| grupo | `CHECK (puntos_exacto BETWEEN 1 AND 10)` y `CHECK (puntos_ganador BETWEEN 0 AND puntos_exacto)` | RN02 |
| miembro_grupo | `UNIQUE (grupo_id, usuario_id)` | RN10 |
| pronostico | `UNIQUE (usuario_id, partido_id)` | RN06 |
| pronostico, partido | `CHECK (goles_local >= 0 AND goles_visitante >= 0)` | RN11 |

El comodín único por usuario, competencia y ronda (RN04) involucra columnas de dos tablas, así que no entra en un índice único de `pronostico`. Se valida en el service dentro de la transacción que guarda el pronóstico, bloqueando los pronósticos del usuario en esa ronda (`SELECT ... FOR UPDATE`).
