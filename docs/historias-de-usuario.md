# Historias de usuario

Las ocho historias cubren el flujo completo, desde el registro hasta el ranking. Cada criterio de aceptación en Gherkin se pasa directamente a un test. Las rutas son relativas a `/api/v1`.

## HU01 — Registro e inicio de sesión

Como visitante quiero registrarme e iniciar sesión para usar el prode con mi cuenta.

```gherkin
Escenario: Registro exitoso
  Dado que no existe un usuario con el email "ana@mail.com"
  Cuando envío POST /auth/register con nombre, email y contraseña válidos
  Entonces recibo 201 y el usuario queda con rol USER

Escenario: Email repetido
  Dado que ya existe un usuario con el email "ana@mail.com"
  Cuando intento registrarme con ese email
  Entonces recibo 409 con el mensaje "El email ya está registrado"

Escenario: Contraseña que no cumple la regla
  Cuando envío POST /auth/register con la contraseña "abcdefgh", sin números
  Entonces recibo 400 con el error DATOS_INVALIDOS
  Y no se crea ningún usuario

Escenario: Login exitoso
  Dado que estoy registrado con el email "ana@mail.com" y la contraseña "secreta123"
  Cuando envío POST /auth/login con esas credenciales
  Entonces recibo 200 con un token de tipo Bearer, su expiración y mis datos

Escenario: Credenciales incorrectas
  Dado que estoy registrado con el email "ana@mail.com"
  Cuando envío POST /auth/login con una contraseña incorrecta o con un email no registrado
  Entonces recibo 401 con el mensaje "Email o contraseña incorrectos"

Escenario: Ruta protegida sin token
  Cuando envío GET /grupos sin el header Authorization
  Entonces recibo 401 con el mensaje "Falta el token de autenticación"
```

La contraseña necesita entre 8 y 72 caracteres, al menos una letra y un número, y como máximo 72 bytes (D07).

## HU02 — Unirse a un grupo

Como usuario quiero unirme a un grupo con un código para competir con mis amigos.

```gherkin
Escenario: Código válido
  Dado que existe un grupo con código "AB12CD34"
  Cuando envío POST /grupos/unirse con ese código
  Entonces recibo 200 y aparezco como miembro del grupo

Escenario: Ya soy miembro
  Dado que ya pertenezco al grupo "AB12CD34"
  Cuando intento unirme otra vez
  Entonces recibo 409

Escenario: Código inexistente
  Dado que no existe un grupo con código "ZZ99ZZ99"
  Cuando envío POST /grupos/unirse con ese código
  Entonces recibo 404
```

## HU03 — Cargar un pronóstico

Como usuario quiero pronosticar el resultado de un partido para sumar puntos.

```gherkin
Escenario: Partido abierto
  Dado un partido PROGRAMADO que empieza mañana
  Cuando envío POST /pronosticos con goles local 2 y visitante 1
  Entonces recibo 201 y el pronóstico queda guardado sin acierto

Escenario: Pronóstico duplicado
  Dado que ya pronostiqué ese partido
  Cuando envío otro POST /pronosticos para el mismo partido
  Entonces recibo 409 y se me indica que use PUT para modificarlo
```

## HU04 — Pronóstico cerrado

Como usuario quiero que nadie pueda pronosticar con el partido empezado para que el prode sea justo.

```gherkin
Escenario: Partido ya iniciado
  Dado un partido cuya hora de inicio ya pasó
  Cuando intento crear o modificar un pronóstico para ese partido
  Entonces recibo 422 con el mensaje "El partido ya comenzó"

Escenario: Partido reprogramado
  Dado un partido cuya hora de inicio original ya pasó
  Y que el administrador lo reprogramó para mañana
  Cuando creo un pronóstico para ese partido
  Entonces recibo 201
```

## HU05 — Cargar un resultado

Como administrador quiero cargar el resultado final para que se calculen los puntos.

```gherkin
Escenario: Cálculo de puntos
  Dado un partido con pronósticos 2-1, 1-0 y 1-1
  Cuando envío PUT /admin/partidos/{id}/resultado con 2-1
  Entonces el partido pasa a FINALIZADO
  Y los pronósticos quedan como EXACTO, GANADOR y ERRADO

Escenario: Usuario sin rol de administrador
  Dado que inicié sesión con rol USER
  Cuando intento cargar un resultado
  Entonces recibo 403
```

## HU06 — Ver el ranking

Como usuario quiero ver el ranking de mi grupo para saber cómo voy.

```gherkin
Escenario: Ranking ordenado
  Dado un grupo donde Ana tiene 10 puntos y Beto tiene 7
  Cuando envío GET /grupos/{id}/ranking
  Entonces Ana aparece primera y Beto segundo

Escenario: Grupo ajeno
  Dado que no pertenezco al grupo
  Cuando pido su ranking
  Entonces recibo 403
```

## HU07 — Reglas propias del grupo

Como creador de un grupo quiero definir el puntaje y habilitar el comodín para que el prode se juegue a nuestra manera.

```gherkin
Escenario: Reglas al crear el grupo
  Cuando envío POST /grupos con exacto 5, ganador 2 y comodín habilitado
  Entonces recibo 201 y el grupo queda con esas reglas

Escenario: Reglas personalizadas
  Dado que creé un grupo y desde su creación no finalizó ningún partido de la competencia
  Cuando envío PUT /grupos/{id}/reglas con exacto 5, ganador 2 y comodín habilitado
  Entonces recibo 200
  Y un pronóstico EXACTO marcado como comodín suma 10 puntos en ese grupo

Escenario: Grupo creado con la temporada empezada
  Dado que la competencia tiene partidos finalizados antes de la creación del grupo
  Y que desde la creación del grupo no finalizó ningún partido
  Cuando envío PUT /grupos/{id}/reglas con reglas válidas
  Entonces recibo 200

Escenario: Reglas bloqueadas
  Dado que finalizó un partido de la competencia que empezó después de la creación del grupo
  Cuando intento cambiar las reglas
  Entonces recibo 422 con el mensaje "Las reglas ya no se pueden modificar"

Escenario: Dos comodines en la misma fecha
  Dado que ya marqué un comodín en la fecha 5
  Cuando intento marcar otro pronóstico de la fecha 5 como comodín
  Entonces recibo 422
```

## HU08 — Partidos que se definen por penales

Como usuario quiero pronosticar quién gana por penales en un partido único para sumar si acierto quién pasa de ronda.

```gherkin
Escenario: Empate sin indicar penales
  Dado un partido PROGRAMADO que se define por penales
  Cuando envío POST /pronosticos con 1-1 sin indicar el ganador por penales
  Entonces recibo 422 con el mensaje "Indicá quién gana por penales"

Escenario: Acierta el marcador y el ganador por penales
  Dado un partido que se define por penales con un pronóstico 1-1 y penales Local
  Cuando el administrador carga 1-1 con penales para Local
  Entonces el pronóstico queda como EXACTO

Escenario: Acierta el marcador pero no el ganador por penales
  Dado un partido que se define por penales con un pronóstico 1-1 y penales Visitante
  Cuando el administrador carga 1-1 con penales para Local
  Entonces el pronóstico queda como ERRADO
```
