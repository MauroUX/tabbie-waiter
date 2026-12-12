# WS-c7 · Después de un corte de 20 s, la recuperación en 5 s o menos

| Repetición | Forma | Desfase del corte (ms) | Fase de la vuelta (ms) | Hora del corte | Hora medida | Demora (ms) | Cumple | Detalle |
|---|---|---|---|---|---|---|---|---|
| 1 | sin-red | 0 | — | 2026-12-12T18:16:44.768998600Z | 2026-12-12T18:17:04.835170300Z | 63 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:04.771738400Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 2 | sin-red | 200 | — | 2026-12-12T18:16:44.969089900Z | 2026-12-12T18:17:05.837465100Z | 865 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:04.972094100Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 3 | sin-red | 401 | — | 2026-12-12T18:16:45.169679300Z | 2026-12-12T18:17:05.824451700Z | 653 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:05.171300900Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 4 | sin-red | 600 | — | 2026-12-12T18:16:45.368911Z | 2026-12-12T18:17:05.837465100Z | 465 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:05.371961200Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 5 | sin-red | 800 | — | 2026-12-12T18:16:45.569781400Z | 2026-12-12T18:17:05.825451500Z | 253 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:05.571479600Z; fase pedida: — ms; faltan: [nada]; no GET: [] |
| 1 | no-responde | 0 | 58 | 2026-12-12T18:16:44.768471900Z | 2026-12-12T18:17:09.781076900Z | 3945 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:05.835959800Z; fase pedida: 50 ms; faltan: [nada]; no GET: [] |
| 2 | no-responde | 201 | 1002 | 2026-12-12T18:16:44.970126100Z | 2026-12-12T18:17:09.781076900Z | 3001 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:06.779478100Z; fase pedida: 1000 ms; faltan: [nada]; no GET: [] |
| 3 | no-responde | 400 | 2000 | 2026-12-12T18:16:45.169679300Z | 2026-12-12T18:17:09.790317500Z | 2012 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:07.778238400Z; fase pedida: 2000 ms; faltan: [nada]; no GET: [] |
| 4 | no-responde | 600 | 3000 | 2026-12-12T18:16:45.369915400Z | 2026-12-12T18:17:09.790317500Z | 1012 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:08.778243100Z; fase pedida: 3000 ms; faltan: [nada]; no GET: [] |
| 5 | no-responde | 800 | 3951 | 2026-12-12T18:16:45.569781400Z | 2026-12-12T18:17:09.781076900Z | 52 | sí | aviso antes de restablecer: sí; restablecida a las 2026-12-12T18:17:09.728919400Z; fase pedida: 3950 ms; faltan: [nada]; no GET: [] |

Cumplen 10 de 10.
