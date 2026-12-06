# Yummi Hibachi & Sushi 0.4.4

## Espacios de cuenta independientes
- Mesas conserva sus 16 cuentas (1–16).
- CALL dispone de 10 espacios (1–10), cada uno con cuenta persistente propia.
- ToGo dispone de 10 espacios (1–10), cada uno con cuenta persistente propia.
- CALL y ToGo son independientes entre sí y de Mesas, incluso cuando comparten el mismo número.
- Al entrar en cualquier espacio se abre la misma pantalla de cuenta usada por Mesas, con acceso a Hibachi y Sushi, cantidades, instrucciones y subtotal.
- Se conserva la base de datos Room existente; las nuevas cuentas usan el campo de número ya disponible y no requieren migración de esquema.

Versión de aplicación: 0.4.4 (versionCode 16).
