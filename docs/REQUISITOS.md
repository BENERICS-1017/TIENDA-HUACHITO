# Requisitos y alcance de la primera versión
- Laptop como servidor y POS en mostrador; Android como cliente LAN para fiados. Sin dependencia de internet en operación; conexión LAN obligatoria.
- Registrar productos, unidades, variantes diferenciadas y existencias; administradores pueden actualizar el precio y fijar el stock final. Compra incrementa stock, venta lo reduce y los cambios manuales de stock generan movimientos con motivo. Guardar precio y costo históricos. Stock no negativo. Cantidades en kg con hasta tres decimales; demás unidades enteras.
- Fiados asociados a clientes, detalle y pagos parciales. Pago no superior a deuda, no constituye venta nueva. Efectivo y transferencia separados.
- Compras inicialmente al contado y proveedor como texto. Resumen por fecha, ingresos/egresos, utilidad bruta de costo promedio ponderado. Ajustes con motivo. Roles ADMIN y SELLER.
- Identificador único y transacción para cada operación comercial; bloqueo de escrituras evita saldos y existencias inconsistentes. Reintento de misma operación en la interfaz. El sistema no sabe qué se vendió si no se registra. Hacer conteos físicos.
- Pendiente: validar tiempos reales con propietario (6–15 clientes por 15 minutos), permisos, métodos de pago, costos iniciales, conversiones, anulaciones, respaldo y arranque.
