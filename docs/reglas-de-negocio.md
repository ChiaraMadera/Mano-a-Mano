# Reglas de negocio

Estas reglas son la lógica central del proyecto y lo que más se testea. Los ejemplos de cada tabla se pasan directamente a casos de test.

## Pronósticos y acierto

- **RN01 — Acierto:** al finalizar un partido, cada pronóstico se clasifica como EXACTO (acierta el resultado), GANADOR (acierta el ganador o el empate) o ERRADO. En los partidos que se definen por penales se aplica RN12.
- **RN05 — Cierre:** un pronóstico se crea o se edita solo si el partido está PROGRAMADO y la hora del servidor es anterior a su hora de inicio. La hora manda: si un partido se reprograma, el cierre se mueve con su nueva hora de inicio.
- **RN06 — Unicidad:** hay un solo pronóstico por usuario y partido. Cuenta en todos los grupos de esa competencia, cada uno con sus propias reglas.
- **RN09 — Sin pronóstico:** un partido sin pronóstico suma 0 puntos.
- **RN11 — Goles:** los goles son enteros mayores o iguales a 0.

## Puntaje y reglas del grupo

- **RN02 — Puntaje por grupo:** cada grupo define cuántos puntos vale un EXACTO (de 1 a 10, por defecto 3) y un GANADOR (de 0 al valor del EXACTO, por defecto 1). ERRADO siempre vale 0.
- **RN03 — Cambio de reglas:** las reglas se pueden definir al crear el grupo; si no se indican, se usan los valores por defecto. Después, el creador puede modificarlas mientras no haya finalizado ningún partido de la competencia cuya hora de inicio sea posterior a la creación del grupo. Así, un grupo creado con la temporada empezada también puede elegir sus reglas.
- **RN04 — Comodín:** el comodín se marca en el pronóstico. Cada usuario puede tener un solo comodín por competencia y fecha o ronda. Duplica los puntos de ese pronóstico en todos los grupos que tengan el comodín habilitado; en el resto vale lo normal. Se puede mover a otro pronóstico de la misma fecha o ronda solo si ninguno de los dos partidos comenzó.
- **RN07 — Recálculo:** al cargar o corregir un resultado se vuelve a clasificar el acierto de todos los pronósticos del partido. Los puntos no se guardan: se calculan con las reglas de cada grupo al pedir el ranking.
- **RN08 — Ranking:** suma de los puntos de cada miembro en los partidos finalizados de la competencia del grupo. Desempata la cantidad de EXACTOS y después el nombre en orden alfabético.

## Penales

- **RN12 — Penales:** solo aplica a los partidos únicos que el administrador marca como "se define por penales" (Copa Argentina, finales a partido único). En las series de ida y vuelta cada partido se evalúa por su marcador y los penales no cuentan.
  - El marcador es el resultado final antes de los penales, incluido el alargue si lo hubo.
  - Si el partido termina empatado, el administrador indica quién ganó por penales. Si no termina empatado, no se indica.
  - Si el usuario pronostica un empate, indica quién gana por penales. Si no pronostica un empate, no lo indica.
  - **EXACTO:** acierta el marcador y, si hubo penales, también quién los ganó.
  - **GANADOR:** acierta quién pasa de ronda (por el marcador o por los penales), sin ser EXACTO.
  - **ERRADO:** no acierta quién pasa de ronda. Esto incluye acertar el marcador de un empate y errarle al ganador de los penales.

## Grupos

- **RN10 — Grupos:** el código de invitación tiene 8 caracteres alfanuméricos en mayúsculas y es único. El creador queda como miembro al crear el grupo y nadie puede unirse dos veces al mismo grupo.

## Ejemplos

### Partido que termina 2-1, con distintas reglas de grupo

| Pronóstico | Acierto | Reglas 3-1 | Reglas 3-1 con comodín | Reglas 5-2 |
| --- | --- | --- | --- | --- |
| 2-1 | EXACTO | 3 | 6 | 5 |
| 1-0 | GANADOR | 1 | 2 | 2 |
| 3-2 | GANADOR | 1 | 2 | 2 |
| 1-1 | ERRADO | 0 | 0 | 0 |
| 0-2 | ERRADO | 0 | 0 | 0 |

### Partido único con penales: Local vs. Visitante, reglas 3-1

Termina 1-1 y gana Local por penales (pasa Local):

| Pronóstico | Acierto | Puntos |
| --- | --- | --- |
| 1-1, penales Local | EXACTO | 3 |
| 0-0, penales Local | GANADOR | 1 |
| 2-1 | GANADOR | 1 |
| 1-1, penales Visitante | ERRADO | 0 |
| 0-1 | ERRADO | 0 |

Termina 2-1 sin penales (pasa Local):

| Pronóstico | Acierto | Puntos |
| --- | --- | --- |
| 2-1 | EXACTO | 3 |
| 1-1, penales Local | GANADOR | 1 |
| 1-1, penales Visitante | ERRADO | 0 |
