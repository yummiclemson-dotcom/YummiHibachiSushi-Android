# Yummi Hibachi & Sushi — versión 0.5.6

## Botón de impresión dentro de la vista previa
- Se coloca el botón principal **IMPRIMIR TICKET** directamente debajo del contenido de la vista previa.
- La vista previa identifica el tipo de cuenta: Mesa, CALL o ToGo.
- El mismo flujo se utiliza para las tres secciones, desde la cuenta abierta correspondiente.
- El botón envía el ticket al diálogo de impresión de Android; el usuario elige el destino disponible.
- No se selecciona otra impresora automáticamente ni se transfieren trabajos entre colas.

## Alcance
- Esta entrega mejora la ubicación y visibilidad del botón. No añade todavía conexión Bluetooth directa mediante el SDK de Star Micronics.
- Para imprimir con la Star TSP100-L0035, debe estar disponible un servicio de impresión Android compatible.

## Compilación
Abrir el proyecto en Android Studio y ejecutar **Build → Assemble Project**. Confirmar `BUILD SUCCESSFUL` antes de instalar.
