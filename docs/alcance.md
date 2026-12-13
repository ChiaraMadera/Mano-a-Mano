# Alcance

## Descripción general

Mano a Mano es una API REST en Java y Spring Boot para jugar al prode del fútbol argentino en grupos privados. Cubre la Liga Profesional, la Copa Argentina, la Copa Libertadores y la Copa Sudamericana. Cada usuario pronostica resultados, el sistema asigna los puntos solo y muestra un ranking por grupo.

Es un proyecto de portfolio para mostrar diseño de APIs, reglas de negocio, seguridad y testing.

## Problema

Los prodes entre amigos se suelen organizar con planillas o por chat. Los puntos se calculan a mano y hay errores o discusiones sobre quién cargó qué y cuándo.

## Objetivo

Automatizar la carga de pronósticos, su cierre al inicio de cada partido, el cálculo de puntos y el ranking.

## Diferencial

Cada grupo define sus propias reglas de puntaje. El creador elige cuántos puntos vale un resultado exacto y cuántos acertar el ganador, y puede habilitar un comodín que duplica los puntos de un partido por fecha o ronda.

## Entra en el MVP

- Registro e inicio de sesión con JWT.
- Las cuatro competencias y sus partidos, cargados por un administrador.
- Partidos únicos que se definen por penales (por ejemplo, Copa Argentina o finales a partido único).
- Grupos privados por competencia, con código de invitación, reglas de puntaje propias y comodín opcional.
- Pronósticos por partido, editables hasta el inicio.
- Cálculo automático del acierto al cargar un resultado.
- Ranking por grupo.

## Queda fuera del MVP

- Frontend: la API se prueba desde Swagger UI o Postman.
- Carga automática del fixture desde una API externa de fútbol.
- Series de ida y vuelta como concepto propio: cada partido se pronostica por separado y en esas series los penales no cuentan (ver [decisiones](decisiones.md#d03--penales-solo-en-partidos-únicos)).
- Pronósticos especiales (campeón, goleador).
- Notificaciones, chat y cualquier tipo de apuesta con dinero.
