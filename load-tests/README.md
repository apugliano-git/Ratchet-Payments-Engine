# Pruebas de carga de holds

Los dos escenarios de k6 miden `POST /holds` con datos sintéticos. Ambos crean un recurso de 10.000 unidades en setup, suben a 10, 50 y 200 usuarios virtuales y reutilizan un JWT durante la carga. A inicia sesión una vez en setup y B recibe el JWT por variable de entorno. La confirmación y el login por operación quedan fuera de esta medición.

## Requisitos

Usá una máquina descartable y [k6](https://grafana.com/docs/k6/latest/set-up/install-k6/). Esta versión usa URLs de loopback fijas. Necesita reservation-service en el puerto 8082 con PostgreSQL, Redis y Redpanda, y un [Cypher](https://github.com/apugliano-git/Cypher-Auth-Service) compatible en el 8080 que sirva las claves JWKS esperadas por reservation-service. El fixture de seed usa una ruta interna de desarrollo. Mantené estos servicios aislados de redes compartidas.

Desde la raíz, proporcioná `CYPHER_EMAIL` y `CYPHER_PASSWORD` de un usuario sintético para A, o `JWT_TOKEN` de esa cuenta para B. En los dos casos exportá también `INTERNAL_AUTH_TOKEN` con el mismo valor que usa reservation-service: el setup lo necesita para crear el recurso. Elegí un directorio de salida nuevo fuera de Git.

```bash
out=$(mktemp -d)
k6 run --out "json=$out/scenario-a.json" load-tests/scenario-a-with-cypher.js
k6 run --out "json=$out/scenario-b.json" load-tests/scenario-b-pregenerated-jwt.js
```

El script acepta cualquier 409 para la métrica de HTTP esperado. El código de estado por sí solo no prueba que se agotó el inventario. Compará throughput, latencia y estados por corrida. Esta revisión del repositorio contiene el protocolo de carga. Las salidas originales, su procedencia y una ejecución reproducible con Cypher quedan fuera de los artefactos publicados.
