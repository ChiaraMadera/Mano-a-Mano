# Diseño de la API REST

La API expone 19 endpoints bajo `/api/v1`. Los de `/admin` exigen el rol ADMIN, y el resto, salvo registro y login, un JWT válido en el header `Authorization: Bearer <token>`.

## Endpoints

| Método | Endpoint | Rol | Descripción | Éxito |
| --- | --- | --- | --- | --- |
| POST | `/auth/register` | Público | Registra un usuario | 201 |
| POST | `/auth/login` | Público | Devuelve el token JWT | 200 |
| GET | `/competencias` | USER | Lista las competencias activas | 200 |
| POST | `/admin/competencias` | ADMIN | Crea una competencia | 201 |
| PUT | `/admin/competencias/{id}` | ADMIN | Edita una competencia | 200 |
| GET | `/competencias/{id}/partidos?ronda=&estado=` | USER | Lista partidos con filtros | 200 |
| POST | `/admin/competencias/{id}/partidos` | ADMIN | Crea un partido con su ronda, su hora y si se define por penales | 201 |
| PUT | `/admin/partidos/{id}` | ADMIN | Edita equipos, ronda, horario o penales de un partido programado | 200 |
| DELETE | `/admin/partidos/{id}` | ADMIN | Elimina un partido sin pronósticos | 204 |
| PUT | `/admin/partidos/{id}/resultado` | ADMIN | Carga o corrige el resultado y clasifica los aciertos | 200 |
| POST | `/grupos` | USER | Crea un grupo, con reglas opcionales | 201 |
| GET | `/grupos` | USER | Lista mis grupos | 200 |
| GET | `/grupos/{id}` | Miembro | Detalle del grupo, sus reglas y sus miembros | 200 |
| PUT | `/grupos/{id}/reglas` | Creador | Cambia el puntaje y habilita el comodín | 200 |
| POST | `/grupos/unirse` | USER | Se une con un código de invitación | 200 |
| GET | `/grupos/{id}/ranking` | Miembro | Ranking calculado con las reglas del grupo | 200 |
| POST | `/pronosticos` | USER | Crea un pronóstico, con `comodin` y `ganadorPenales` opcionales | 201 |
| PUT | `/pronosticos/{id}` | Dueño | Modifica goles, penales o comodín de un pronóstico abierto | 200 |
| GET | `/pronosticos/mios?competenciaId=` | USER | Mis pronósticos con su acierto | 200 |

## Ejemplos

### Registrarse

`POST /api/v1/auth/register`

```json
{ "nombre": "Ana", "email": "ana@mail.com", "password": "secreta123" }
```

- `nombre`: obligatorio, hasta 100 caracteres.
- `email`: obligatorio, con formato válido y hasta 255 caracteres. Se guarda sin espacios en los extremos y en minúsculas, así `Ana@Mail.com` y `ana@mail.com` son el mismo usuario.
- `password`: obligatoria, entre 8 y 72 caracteres, con al menos una letra y un número, y como máximo 72 bytes en UTF-8 (el límite de BCrypt). Los caracteres se cuentan en code points: un emoji vale uno.

Responde `201` con el usuario creado, siempre con rol `USER`. Nunca devuelve la contraseña ni su hash:

```json
{ "id": 1, "nombre": "Ana", "email": "ana@mail.com", "rol": "USER" }
```

Un email ya registrado devuelve `409 EMAIL_DUPLICADO`, y un dato inválido `400 DATOS_INVALIDOS`.

### Iniciar sesión

`POST /api/v1/auth/login`

```json
{ "email": "ana@mail.com", "password": "secreta123" }
```

El email se normaliza igual que en el registro. Responde `200` con el token, su tipo, el instante en que expira (ISO 8601 en UTC) y el usuario:

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tipo": "Bearer",
  "expiraEn": "2026-12-09T17:30:00Z",
  "usuario": { "id": 1, "nombre": "Ana", "email": "ana@mail.com", "rol": "USER" }
}
```

El token es un JWT firmado con HS256: `sub` es el id del usuario y el claim `rol` su rol. Dura lo que indique `JWT_EXPIRATION` (por defecto 2 horas). Se envía en el header `Authorization: Bearer <token>`.

Un email inexistente o una contraseña incorrecta devuelven `401 CREDENCIALES_INVALIDAS` con el mismo mensaje, para no revelar qué emails están registrados. Una contraseña de más de 72 bytes también devuelve ese `401` sin compararla nunca con la guardada (solo se hace la comparación ficticia que iguala los tiempos): BCrypt solo mira los primeros 72 bytes, así que la real con un sufijo no puede abrir la cuenta, y una contraseña enorme no llega a BCrypt. El cuerpo del pedido igual se lee completo: en producción conviene limitar el tamaño del cuerpo de `/auth/login` en el proxy o servidor delante de la API. Un email o una contraseña en blanco devuelven `400 DATOS_INVALIDOS`.

### Crear un grupo

`POST /api/v1/grupos`

```json
{
  "nombre": "Los del barrio",
  "competenciaId": 1,
  "reglas": { "puntosExacto": 5, "puntosGanador": 2, "comodinHabilitado": true }
}
```

`reglas` es opcional; sin ella el grupo queda con 3-1 y sin comodín.

### Cargar un pronóstico

`POST /api/v1/pronosticos`

```json
{
  "partidoId": 42,
  "golesLocal": 1,
  "golesVisitante": 1,
  "ganadorPenales": "LOCAL",
  "comodin": false
}
```

`ganadorPenales` solo se envía si el partido se define por penales y el pronóstico es un empate (RN12).

### Cargar un resultado

`PUT /api/v1/admin/partidos/42/resultado`

```json
{ "golesLocal": 1, "golesVisitante": 1, "ganadorPenales": "LOCAL" }
```

### Ver el ranking

`GET /api/v1/grupos/7/ranking`

```json
[
  { "posicion": 1, "usuarioId": 3, "nombre": "Ana", "puntos": 10, "exactos": 2 },
  { "posicion": 2, "usuarioId": 5, "nombre": "Beto", "puntos": 7, "exactos": 1 }
]
```

## Errores

| Código | Cuándo |
| --- | --- |
| 400 | Datos de entrada inválidos (Bean Validation) |
| 401 | Credenciales incorrectas en el login, o falta el token o es inválido |
| 403 | El rol o la pertenencia al grupo no alcanzan |
| 404 | El recurso no existe, incluido un código de invitación inexistente |
| 409 | Duplicado: email registrado, pronóstico existente o miembro repetido |
| 422 | Regla de negocio violada, como pronosticar un partido iniciado |

Todos los errores devuelven el mismo formato, generado por un `@RestControllerAdvice`:

```json
{
  "status": 422,
  "error": "PRONOSTICO_CERRADO",
  "mensaje": "El partido ya comenzó",
  "timestamp": "2026-12-09T15:30:00Z",
  "path": "/api/v1/pronosticos"
}
```

Las rutas públicas (`/auth/**`, Swagger UI, `/v3/api-docs/**` y `/error`) ignoran un header `Authorization` inválido en vez de responder 401. En una ruta protegida, un header que no empieza con `Bearer ` cuenta como falta de token.

### Catálogo de errores de negocio

| `error` | Código | Mensaje | Regla |
| --- | --- | --- | --- |
| `DATOS_INVALIDOS` | 400 | Un `campo: motivo` por cada error, separados por `; ` y ordenados por campo; por ejemplo `password: debe tener al menos una letra y un número` | RF01, RF02 |
| `CREDENCIALES_INVALIDAS` | 401 | Email o contraseña incorrectos | RF02, HU01 |
| `NO_AUTENTICADO` | 401 | Falta el token de autenticación | RNF01 |
| `TOKEN_INVALIDO` | 401 | El token es inválido o expiró | RNF01 |
| `ACCESO_DENEGADO` | 403 | No tenés permiso para realizar esta acción | RNF02 |
| `EMAIL_DUPLICADO` | 409 | El email ya está registrado | HU01 |
| `MIEMBRO_DUPLICADO` | 409 | Ya sos miembro de este grupo | RN10 |
| `PRONOSTICO_DUPLICADO` | 409 | Ya pronosticaste este partido; usá PUT para modificarlo | RN06 |
| `PRONOSTICO_CERRADO` | 422 | El partido ya comenzó | RN05 |
| `REGLAS_BLOQUEADAS` | 422 | Las reglas ya no se pueden modificar | RN03 |
| `COMODIN_DUPLICADO` | 422 | Ya tenés un comodín en esta fecha | RN04 |
| `PENALES_REQUERIDOS` | 422 | Indicá quién gana por penales | RN12 |
| `PENALES_NO_CORRESPONDEN` | 422 | Este pronóstico no lleva ganador por penales | RN12 |
| `PARTIDO_CON_PRONOSTICOS` | 422 | El partido ya tiene pronósticos | RF04 |
