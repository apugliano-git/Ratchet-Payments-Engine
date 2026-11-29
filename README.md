# Ratchet Payments Engine

Cuando dos personas intentan reservar la última unidad, el backend tiene que decidir quién la retiene, devolverla al vencer y registrar la confirmación aunque falle la mensajería. Ratchet explora ese problema con reservas temporales de inventario limitado.

Implementé el ciclo de vida del hold, el control concurrente de stock en PostgreSQL, el outbox transaccional y la deduplicación de confirmaciones. Spring Security valida JWT emitidos por [Cypher](https://github.com/apugliano-git/Cypher-Auth-Service). Redpanda transporta los eventos y el consumidor de Ratchet registra las confirmaciones recibidas.

| Qué revisar | Implementación | Prueba |
| --- | --- | --- |
| Dos solicitudes compiten por la última unidad | [HoldService](reservation-service/src/main/java/com/ratchet/reservation/service/HoldService.java) | [HoldServiceConcurrencyTest](reservation-service/src/test/java/com/ratchet/reservation/HoldServiceConcurrencyTest.java) |
| La confirmación persiste un evento que se publica después | [OutboxPublisherScheduler](reservation-service/src/main/java/com/ratchet/reservation/scheduler/OutboxPublisherScheduler.java) | [OutboxIntegrationTest](reservation-service/src/test/java/com/ratchet/reservation/outbox/OutboxIntegrationTest.java) y [OutboxFailureIntegrationTest](reservation-service/src/test/java/com/ratchet/reservation/outbox/OutboxFailureIntegrationTest.java) |

## Verificación local

Usá JDK 21, Maven y Docker. Corré los tests desde la raíz en un entorno descartable. EmbeddedKafka usa un puerto efímero. Las pruebas de componentes usan infraestructura efímera o mocks según el caso.

```bash
mvn -B -fae clean verify
```

La verificación local del 28 de noviembre de 2026 ejecutó 57 casos con JDK 21 y Docker. Pasaron los 41 de reserva, 11 de pago y 5 de notificación. Maven deja los reportes en `target/surefire-reports/` de cada módulo.

[Protocolos de carga](load-tests/README.md) describe dos escenarios sintéticos de creación de holds. Una sesión HTTP completa requiere desplegar las dependencias locales y configurar Cypher. Las pruebas de componentes son el punto de entrada desde un checkout limpio.

## Diseño y límites

- **Reservation** gestiona stock, holds y expiración. Redis avisa de vencimientos y un barrido consulta PostgreSQL. El cambio de estado y el evento outbox comparten una transacción. La publicación posterior permite entregas repetidas.
- **Payment** incluye un prototipo de webhook y reconciliación, con pruebas locales de aceptación y deduplicación. La comprobación contra un proveedor real y la validación comercial del pago quedan fuera de la evidencia de esta revisión.
- **Notification** registra confirmaciones por `eventId`. **Inventory** contiene la aplicación y su health check.
- `reservation.events.v1` usa `resourceId` como clave Kafka. El sobre contiene `eventId`, `eventType`, `eventVersion`, `occurredAt`, `resourceId`, `holderRef` y `payload`. [Nexa](https://github.com/apugliano-git/Nexa-data-engineering-pipeline) muestra el lado de datos del flujo.
- Los tipos de evento son `RESERVATION_HOLD_CREATED`, `RESERVATION_CONFIRMED`, `RESERVATION_RELEASED`, `RESERVATION_EXPIRED` y `RESERVATION_REJECTED`. El último representa stock insuficiente y su payload omite `holdId`.
- Ejecutá esta revisión solo en un entorno local aislado y con fixtures sintéticos. Las rutas internas y la configuración de desarrollo requieren endurecimiento antes de exponer servicios.

El [changelog de integración](docs/CHANGELOG_payment_integration.md) y la [auditoría operacional histórica](docs/OPERATIONAL_AUDIT.md) documentan decisiones y pruebas de revisiones anteriores.
