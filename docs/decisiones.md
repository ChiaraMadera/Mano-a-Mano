# Decisiones

Registro de las decisiones de diseño del proyecto y su motivo. Una decisión nueva se agrega al final; una que cambia se marca como reemplazada, no se borra.

## D01 — Reglas al crear el grupo y bloqueo desde su creación

**Contexto:** la versión inicial bloqueaba las reglas apenas hubiera algún partido finalizado en la competencia. Un grupo creado con la temporada empezada nunca podía personalizar su puntaje.

**Decisión:** `POST /grupos` acepta reglas opcionales, y `PUT /grupos/{id}/reglas` se permite mientras no haya finalizado ningún partido que empezó después de la creación del grupo (RN03).

**Consecuencia:** el ranking sigue sumando todos los partidos finalizados de la competencia (RN08). Como los puntos se calculan al pedir el ranking (RN07), un cambio de reglas también se aplica a los partidos anteriores a la creación del grupo.

## D02 — Comodín global en el pronóstico

**Contexto:** hay un solo pronóstico por usuario y partido, compartido por todos los grupos (RN06).

**Decisión:** el comodín es un atributo del pronóstico, uno por usuario, competencia y ronda, y vale en todos los grupos que lo tengan habilitado (RN04).

**Alternativa descartada:** un comodín por grupo, que necesita una tabla extra y endpoints con `grupoId`.

## D03 — Penales solo en partidos únicos

**Contexto:** en las copas hay partidos que se definen por penales. En las series de ida y vuelta, los penales se patean por el resultado global y no por el marcador del partido.

**Decisión:** los penales cuentan solo en los partidos únicos marcados con `definePorPenales`. EXACTO exige el marcador y el ganador por penales; GANADOR es acertar quién pasa de ronda (RN12). En las series de ida y vuelta, cada partido se evalúa por su marcador.

**Alternativas descartadas:** contar los penales también en las series (necesita un concepto de serie en el modelo) e ignorar siempre los penales.

## D04 — El cierre depende de la hora, no del estado

**Decisión:** un pronóstico se acepta solo si la hora del servidor es anterior a la hora de inicio del partido (RN05). El scheduler que pasa partidos a EN_JUEGO es informativo.

**Motivo:** la regla no depende de que el scheduler corra a tiempo, y la reprogramación de un partido mueve el cierre sin pasos extra.

## D05 — Administrador inicial por variables de entorno

**Decisión:** el ADMIN se crea al arrancar a partir de `ADMIN_EMAIL` y `ADMIN_PASSWORD`, si no existe.

**Alternativa descartada:** un seed en una migración de Flyway, que dejaría una contraseña o su hash versionados en el repositorio.

## D06 — Unicidad garantizada en la base

**Decisión:** email, código de invitación, membresía y pronóstico por partido tienen constraints `UNIQUE` en PostgreSQL. El comodín por ronda se valida en el service con bloqueo de filas.

**Motivo:** una validación solo en el service no frena dos pedidos concurrentes.
