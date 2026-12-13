# Cómo contribuir

El repositorio se trabaja como en un equipo real: nada entra a `main` sin pull request.

## Ramas

- `main`: protegida, siempre desplegable.
- `feature/<tema>`: funcionalidades nuevas, por ejemplo `feature/calculo-puntaje`.
- `fix/<tema>`: correcciones.
- `docs/<tema>`: cambios en documentación.

## Commits

Se usa Conventional Commits, en español:

- `feat: calcular puntos al cargar resultado`
- `fix: validar goles negativos`
- `test: casos de puntaje`
- `docs: agregar historias de usuario`

## Pull requests

- Una funcionalidad por PR, con descripción.
- Revisión de CodeRabbit y tests de GitHub Actions en verde antes de mergear.
- Si el cambio modifica una regla, un endpoint o el modelo, el PR actualiza el documento correspondiente en `docs/`.
