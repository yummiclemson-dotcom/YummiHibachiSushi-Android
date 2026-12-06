# Yummi Hibachi & Sushi — Catálogo integrado

## Cambios de esta versión
- Catálogo Hibachi integrado con 81 productos en 10 categorías y los precios proporcionados.
- Se conserva el código/número visible del menú, incluidos sufijos como 27a, 49b y 51a.
- Se eliminó el asterisco de Steak and scallops; queda como producto 14 de Combinations a $19.45.
- Catálogo Sushi con los 24 rolls y precios ya definidos.
- Desde la cuenta de una mesa se puede abrir Hibachi o Sushi, elegir categoría y agregar productos.
- Los productos se guardan como líneas de la cuenta local; el subtotal se actualiza desde las líneas guardadas.
- Versión Android incrementada a 0.2.0 (versionCode 2).

## Compilación
Abrir el proyecto en Android Studio con Gradle JDK 21, sincronizar y ejecutar Build > Assemble Project. Después Build > Generate App Bundles or APKs > Build APK(s).

## Alcance pendiente
Esta etapa agrega productos básicos a la cuenta. Los modificadores, instrucciones especiales, edición de cantidades, flujo de envío a cocina, impresoras y pedidos CALL aún requieren integración posterior. El precio unitario se guarda como snapshot en cada línea.
