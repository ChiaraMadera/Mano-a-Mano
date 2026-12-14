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

## D07 — Regla de contraseñas "8+ con letra y número"

**Decisión:** la contraseña tiene entre 8 y 72 caracteres, al menos una letra y al menos un número, y como máximo 72 bytes en UTF-8. Los caracteres se cuentan en code points, así un emoji vale uno. La regla se define una sola vez, en la anotación `@PasswordSegura`, y la usan el registro y el administrador inicial.

**Motivo:** BCrypt solo usa los primeros 72 bytes, y una contraseña de 72 caracteres o menos con letras acentuadas puede superarlos. `@Size` cuenta unidades UTF-16: con 3 emoji, 5 caracteres visibles pasaban el mínimo de 8.

## D08 — Qué devuelven el registro y el login

**Decisión:** `POST /auth/register` devuelve solo el usuario creado (`id`, `nombre`, `email`, `rol`), sin token. `POST /auth/login` devuelve el token, su tipo (`Bearer`), el instante en que expira y el usuario.

**Motivo:** el cliente sabe hasta cuándo vale el token y muestra los datos del usuario sin otra llamada. Para operar después de registrarse hay que hacer login.

## D09 — Email normalizado

**Decisión:** el email se guarda y se busca sin espacios en los extremos y en minúsculas, en el registro, el login y el administrador inicial.

**Motivo:** la constraint `UNIQUE` de PostgreSQL distingue mayúsculas; sin normalizar, `Ana@Mail.com` y `ana@mail.com` serían dos usuarios.

## D10 — El mismo 401 para email inexistente y contraseña incorrecta

**Decisión:** los dos casos responden `401 CREDENCIALES_INVALIDAS` con el mensaje "Email o contraseña incorrectos". Con un email inexistente igual se compara la contraseña contra un hash BCrypt ficticio.

**Motivo:** ni el mensaje ni el tiempo de respuesta revelan qué emails están registrados.

## D11 — `JWT_SECRET` validado al arrancar

**Decisión:** `JWT_SECRET` es un texto Base64 que decodificado tiene al menos 32 bytes, la clave mínima de HS256. Si falta, no es Base64 o es corto, la aplicación no arranca y el mensaje dice cómo generarlo (`openssl rand -base64 32`). `JWT_EXPIRATION` es una duración ISO 8601 positiva y en segundos enteros (el claim `exp` del JWT no guarda fracciones, así que `expiraEn` y `exp` siempre coinciden), por defecto `PT2H`.

**Motivo:** un secreto débil o mal cargado se detecta al desplegar y no cuando falla el primer login.

## D12 — El administrador inicial falla rápido

**Decisión:** si `ADMIN_EMAIL` o `ADMIN_PASSWORD` faltan, el email no es válido o la contraseña no cumple D07, la aplicación no arranca y el mensaje nombra la variable a corregir, sin mostrar la contraseña. El administrador se crea antes de que el servidor web acepte pedidos (al terminar de crear los beans, no en un `ApplicationRunner`), así nadie puede registrarse con `ADMIN_EMAIL` en la ventana de arranque de esa instancia. Si ya existe un ADMIN con ese email, no se toca: ni su contraseña ni su rol. Si existe una cuenta con ese email y otro rol, la aplicación no arranca y el mensaje dice que esa cuenta existe con rol USER y que hay que usar otro `ADMIN_EMAIL` o corregir la cuenta. Si otra instancia crea el email al mismo tiempo, la violación de `uk_usuario_email` hace releer la cuenta y aplicar la misma regla.

**Motivo:** un administrador con una contraseña débil, o una API arrancada sin administrador, se descubre tarde. Antes, una cuenta USER con `ADMIN_EMAIL` dejaba la API sin administrador y sin aviso. Las variables se validan al crear el bean y no con `@Validated`, porque el reporte de Spring Boot de una propiedad inválida muestra el valor rechazado.

**Límite:** la protección de la ventana de arranque vale por instancia. En un deploy escalonado que cambia `ADMIN_EMAIL` a un email nuevo, las instancias viejas siguen aceptando `POST /auth/register`: si alguien registra ese email antes de que arranquen las nuevas, estas no arrancan y quedan reiniciándose. Para cambiar `ADMIN_EMAIL` sin ese riesgo, creá primero esa cuenta con rol ADMIN directamente en la base, o usá un email de un dominio que solo vos controles, y recién después desplegá.

## D13 — `UsuarioDetailsService` solo para quitar el usuario en memoria

**Decisión:** existe un `UserDetailsService` que lee la tabla `usuario`, pero las requests se autentican con el JWT en un filtro propio y el login lo resuelve `AuthService`.

**Motivo:** sin ese bean, Spring Boot crea un usuario en memoria y loguea "Using generated security password" en cada arranque.
