# Yummi Hibachi & Sushi — versión 0.5.5

## Botón de impresión en vistas previas
- Se agrega «IMPRIMIR TICKET» a la vista previa del ticket de cocina de la cuenta.
- La misma vista previa se utiliza para cuentas de Mesas, CALL y ToGo; el nombre del trabajo identifica la sección y el número correspondiente.
- El botón abre el diálogo de impresión de Android y entrega el ticket como recibo de texto monoespaciado.
- El usuario confirma el destino desde el diálogo del sistema; la app no cambia automáticamente de impresora ni transfiere trabajos.

## Alcance de esta entrega
- Esta versión implementa el botón y el flujo de impresión del sistema Android. No integra todavía el SDK Bluetooth directo de Star Micronics. Para imprimir por Bluetooth, la Star TSP100-L0035 debe aparecer como destino disponible en un servicio de impresión Android compatible; el emparejamiento por sí solo no garantiza que aparezca.

## Base técnica
- Parte del proyecto 0.5.4.
- Android versionCode 27 / versionName 0.5.5.

## Compilación
Abrir la carpeta del proyecto en Android Studio y ejecutar **Build → Assemble Project**. Confirmar `BUILD SUCCESSFUL` antes de instalar.
