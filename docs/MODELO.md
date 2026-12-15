# Modelo de datos
```mermaid
erDiagram
 tproduct ||--o{ tsale_detail : vendido
 tproduct ||--o{ tpurchase_detail : adquirido
 tproduct ||--o{ tstock : movimientos
 tcustomer ||--o{ tsale : fiado
 tcustomer ||--o{ tpayment : abona
 tsale ||--|{ tsale_detail : contiene
 tpurchase ||--|{ tpurchase_detail : contiene
 toperation ||--o| tsale : identifica
 toperation ||--o| tpurchase : identifica
 toperation ||--o| tpayment : identifica
 toperation ||--o| tcash : registra
 toperation ||--o{ tstock : genera
```
`tcustomer.balance` se actualiza de forma atómica con ventas a crédito y abonos. `tstock` conserva los movimientos. `tcash` tiene una fila como máximo por operación. `tlock` serializa las escrituras de esta tienda. El actor es el identificador JWT sub. Keycloak conserva cuentas en BD separada. El SQL es la fuente exacta del esquema.
