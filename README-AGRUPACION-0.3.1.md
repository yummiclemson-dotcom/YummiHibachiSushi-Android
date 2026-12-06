# Yummi Hibachi & Sushi 0.3.1

## Corrección de agrupamiento de productos

Al agregar nuevamente un producto que ya existe en la misma cuenta, la aplicación ahora incrementa la cantidad de la línea pendiente existente en lugar de crear otra línea.

El agrupamiento ocurre únicamente cuando coinciden exactamente: cuenta, menú, producto, precio unitario, extras/modificadores e instrucciones. Las líneas ya enviadas a cocina no se modifican ni se agrupan con nuevas adiciones; se crea una nueva línea pendiente para respetar la impresión incremental.

La operación de buscar e incrementar se ejecuta dentro de una transacción de Room para evitar duplicados por toques rápidos. La actualización conserva las cuentas y líneas existentes.

Versión Android: 0.3.1 (versionCode 4).
