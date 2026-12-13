# Requisitos

## Requisitos funcionales

El MVP tiene 16 requisitos funcionales. Los de prioridad alta forman el núcleo que tiene que funcionar de punta a punta.

| ID | Requisito | Actor | Prioridad |
| --- | --- | --- | --- |
| RF01 | Registrarse con nombre, email y contraseña | Visitante | Alta |
| RF02 | Iniciar sesión y obtener un token JWT | Visitante | Alta |
| RF03 | Crear, editar y listar competencias (Liga Profesional, Copa Argentina, Libertadores, Sudamericana) | Admin | Alta |
| RF04 | Crear, editar y eliminar partidos de una competencia, indicando su fecha o ronda y si se define por penales | Admin | Alta |
| RF05 | Listar los partidos de una competencia, filtrando por fecha o ronda y por estado | Usuario | Alta |
| RF06 | Crear un grupo para una competencia, con reglas de puntaje opcionales; el sistema genera un código de invitación | Usuario | Alta |
| RF07 | Unirse a un grupo con su código de invitación | Usuario | Alta |
| RF08 | Cargar un pronóstico para un partido programado | Usuario | Alta |
| RF09 | Modificar un pronóstico antes del inicio del partido | Usuario | Alta |
| RF10 | Cargar el resultado de un partido, con el ganador por penales si corresponde, y clasificar el acierto de sus pronósticos | Admin | Alta |
| RF11 | Ver el ranking de un grupo, calculado con las reglas de ese grupo | Miembro | Alta |
| RF12 | Ver sus propios pronósticos con su acierto | Usuario | Media |
| RF13 | Pasar automáticamente los partidos a EN_JUEGO al llegar su hora de inicio | Sistema | Media |
| RF14 | Modificar las reglas de puntaje del grupo y habilitar el comodín | Creador del grupo | Alta |
| RF15 | Marcar un pronóstico como comodín, uno por fecha o ronda | Usuario | Media |
| RF16 | Ver el detalle de un grupo y sus miembros | Miembro | Media |

## Requisitos no funcionales

Los requisitos no funcionales siguen las características de calidad de ISO 25010. Las cifras son metas del proyecto y se pueden ajustar.

| ID | Característica | Requisito |
| --- | --- | --- |
| RNF01 | Seguridad | Contraseñas hasheadas con BCrypt; todos los endpoints, salvo registro y login, requieren JWT |
| RNF02 | Seguridad | Los endpoints `/admin/**` solo aceptan el rol ADMIN; un usuario solo ve los grupos y rankings de los que es miembro y solo modifica sus pronósticos |
| RNF03 | Seguridad | Ninguna credencial queda en el repositorio: el secreto JWT, la base de datos y el administrador inicial se configuran por variables de entorno |
| RNF04 | Mantenibilidad | Arquitectura en capas (controller, service, repository) con DTOs; las entidades JPA nunca se exponen en la API |
| RNF05 | Testabilidad | 100% de cobertura en la clasificación del acierto y el cálculo de puntaje y al menos 70% en la capa de servicio, verificado con JaCoCo en el CI |
| RNF06 | Usabilidad de la API | Documentación OpenAPI en Swagger UI; errores con formato JSON uniforme y código HTTP correcto |
| RNF07 | Fiabilidad | Datos de entrada validados con Bean Validation; fechas guardadas en UTC y expuestas en ISO 8601 |
| RNF08 | Fiabilidad | Las reglas de unicidad (email, pronóstico, comodín, código de invitación, membresía) se garantizan con constraints en la base, no solo en el service |
| RNF09 | Eficiencia | El ranking de un grupo de 50 miembros con 100 partidos responde en menos de 500 ms |
| RNF10 | Portabilidad | La API y PostgreSQL se levantan con un solo `docker compose up` |
