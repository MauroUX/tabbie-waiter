# Registro de bloqueos

> Una fila por cada dato que frenan los hooks de `.claude/hooks/`: la fecha, el hook, la regla y el archivo o el destino. Nunca el valor.

| Fecha (UTC) | Hook | Regla | Archivo o destino |
|---|---|---|---|
| 2026-11-16T20:26:13Z | datos-que-no-salen | regla 1 · archivo que no se versiona | `tmp-prueba/credencial.json` |
| 2026-11-17T21:53:40Z | datos-que-no-salen | regla 4 · correo fuera de los dominios de ejemplo | `.claude/skills/commit/SKILL.md` |
| 2026-11-18T23:17:08Z | datos-que-no-salen | regla 4 · correo fuera de los dominios de ejemplo | `replica/tests/package-lock.json` |
| 2026-11-19T21:55:37Z | datos-que-no-salen | regla 3 · variable secreta con valor | `replica/tests/apoyo/redis.ts` |
| 2026-12-11T23:18:40Z | ramas-protegidas | regla 2 · push forzado | `mc/tk-08-simulador-ordenes` |
