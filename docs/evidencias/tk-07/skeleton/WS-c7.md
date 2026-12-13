# WS-c7 · Después de un corte de 20 s, la recuperación en 5 s o menos

| Repetición | Forma | Desfase del corte (ms) | Fase de la vuelta (ms) | Hora del corte | Hora medida | Demora (ms) | Cumple | Detalle |
|---|---|---|---|---|---|---|---|---|
| 1 | sin-red | 0 | — | 2026-12-12T22:10:57.237215400Z | 2026-12-12T22:11:17.281038700Z | 41 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:17.239924Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 2 | sin-red | 216 | — | 2026-12-12T22:10:57.450236900Z | 2026-12-12T22:11:18.281517500Z | 827 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:17.454047700Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 3 | sin-red | 400 | — | 2026-12-12T22:10:57.634925Z | 2026-12-12T22:11:18.283518700Z | 645 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:17.637916800Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 4 | sin-red | 600 | — | 2026-12-12T22:10:57.833118900Z | 2026-12-12T22:11:18.293052Z | 458 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:17.834994500Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 5 | sin-red | 801 | — | 2026-12-12T22:10:58.037437300Z | 2026-12-12T22:11:18.283019Z | 244 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:18.038828Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 1 | no-responde | 0 | 50 | 2026-12-12T22:10:57.237215400Z | 2026-12-12T22:11:22.268454100Z | 3955 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:18.313102300Z; fase pedida: 50 ms; faltan: [nada]; no GET: [] |
| 2 | no-responde | 214 | 1001 | 2026-12-12T22:10:57.450736200Z | 2026-12-12T22:11:22.246396700Z | 3004 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:19.241733500Z; fase pedida: 1000 ms; faltan: [nada]; no GET: [] |
| 3 | no-responde | 400 | 2000 | 2026-12-12T22:10:57.636265900Z | 2026-12-12T22:11:22.245895200Z | 2004 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:20.241337700Z; fase pedida: 2000 ms; faltan: [nada]; no GET: [] |
| 4 | no-responde | 600 | 3001 | 2026-12-12T22:10:57.835162100Z | 2026-12-12T22:11:22.245895200Z | 1003 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:21.242064500Z; fase pedida: 3000 ms; faltan: [nada]; no GET: [] |
| 5 | no-responde | 800 | 3950 | 2026-12-12T22:10:58.037437300Z | 2026-12-12T22:11:22.246396700Z | 55 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T22:11:22.191222400Z; fase pedida: 3950 ms; faltan: [nada]; no GET: [] |

Cumplen 10 de 10.
