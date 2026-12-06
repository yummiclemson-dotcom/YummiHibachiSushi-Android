# Yummi Hibachi & Sushi — versión 0.3.4

Cambios de esta versión:
- La navegación inferior utiliza los insets del sistema para mantenerse por encima de la barra de navegación de Android.
- Cada línea de producto en la cuenta incluye − a la izquierda y + a la derecha.
- − resta una unidad; al llegar a cero elimina esa línea de la cuenta.
- + agrega una unidad a esa misma línea, conservando su precio, modificadores e instrucciones.
- El contador de productos y el subtotal se actualizan desde los datos guardados en Room.

Para compilar: abrir la carpeta del proyecto en Android Studio y ejecutar Build > Build Bundle(s) / APK(s) > Build APK(s).
