# Yummi Hibachi & Sushi — proyecto Android

Proyecto fuente Android en Kotlin, Jetpack Compose y Room (base de datos local).

## Requisitos
- Android Studio reciente (recomendado Ladybug o posterior).
- JDK 17.
- Android SDK Platform 35.
- Conexión a Internet durante la primera sincronización para descargar Gradle y dependencias.

## Abrir
1. Descomprime el ZIP.
2. En Android Studio elige **Open** y selecciona la carpeta `YummiHibachiSushi-Android` (la que contiene `settings.gradle.kts`).
3. Espera a que Gradle sincronice y acepte instalar los componentes SDK que solicite.
4. Ejecuta en un emulador o teléfono Android conectado por USB.

## Estado de esta entrega
- Las 16 mesas abren una cuenta individual mediante Room.
- Si una mesa ya tiene una cuenta abierta, se recupera esa misma cuenta en lugar de crear otra.
- Las cuentas se guardan en `yummi-local.db` y permanecen al cerrar y volver a abrir la app.
- La pantalla de cuenta identifica la mesa y muestra las líneas de pedido que existan en la base de datos.
- Se ajustó el tamaño de los números para que 11, 12, 15 y 16 no se partan en dos líneas.
- Se conserva el esquema Room para cuentas, líneas de pedido y trabajos de cocina.

**Alcance pendiente:** este cambio conecta la apertura y persistencia de las cuentas de mesa. La interfaz para agregar productos desde los catálogos Hibachi y Sushi, modificadores, envío incremental a cocina, pagos/cierre, impresión Bluetooth Star TSP143IIIBI, pedidos CALL, pantalla Pedidos, Administración, impresoras y respaldos aún requieren implementación. Esta entrega no se ha compilado ni probado en un dispositivo físico en este entorno.

## Nota técnica
El ZIP contiene `gradle/wrapper/gradle-wrapper.properties` y el script `PREPARAR-GRADLE-WRAPPER.bat`. Si la copia local ya tiene el Gradle Wrapper generado, conserva esos archivos al actualizar el proyecto. Si no, ejecuta el script en Windows antes de sincronizar.
