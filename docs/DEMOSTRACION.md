# Guía breve para la exposición

Usa una instancia con datos ficticios preparada de antemano. Ten a mano dos cuentas de demostración (administrador y vendedor), un producto por unidad con stock 2 y precio S/ 70,00, un producto por peso y un cliente sin deuda. No muestres contraseñas, tokens ni el archivo de entorno al compartir pantalla.

| Paso | Qué mostrar y cómo comprobarlo |
| --- | --- |
| 1. Ingreso | Abre la portada, ingresa como vendedor y muestra que caja administrativa no aparece. Ingresa como administrador para el recorrido siguiente. |
| 2. Venta al fiado | Vende una unidad al cliente. Verifica stock 1, deuda S/ 70,00, venta en el historial y ausencia de ese importe en el ingreso de caja. |
| 3. Abono | Registra S/ 30,00 en efectivo. Muestra deuda S/ 40,00 y el abono de S/ 30,00 en caja. La venta original no vuelve a contarse. |
| 4. Venta por peso | Ingresa 0,025 kg de un producto con precio S/ 85,40/kg y muestra el subtotal de S/ 2,14. |
| 5. Inventario y caja | Compara los movimientos con el stock y la deuda. Explica por qué ventas, flujo de caja y utilidad bruta estimada son cifras diferentes. |
| 6. Evidencia técnica | Abre los reportes de [pruebas y cobertura](VERIFICACION.md) generados para el commit de la demo. Distingue la evidencia nueva, la histórica y el estado de SonarQube. |

Si falla una operación, conserva el estado y muestra el mensaje antes de reintentar. Para explicar idempotencia y atomicidad sin forzar una caída durante la presentación, usa las pruebas automatizadas en lugar de simular el fallo sobre la tienda operativa. Para mostrar concurrencia, utiliza únicamente la [instancia aislada](VERIFICACION.md#concurrencia-con-escritura).
