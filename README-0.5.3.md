# Yummi Hibachi & Sushi — versión 0.5.3

## Agrupación manual de Sushi en la cuenta
- Cada artículo Sushi de la cuenta muestra una casilla para seleccionarlo.
- Se pueden agrupar dos o más Sushi consecutivos seleccionados.
- La selección debe contener únicamente Sushi y no puede saltarse artículos intermedios.
- Agrupar no cambia el ORDER de los productos. Hibachi u otro artículo entre Sushi impide formar un grupo que los atraviese.
- Los artículos agrupados conservan nombre/número de catálogo, cantidad, extras e instrucciones.
- El ticket mantiene el ORDER de la cuenta y omite el separador entre artículos consecutivos del mismo grupo.
- Se pueden seleccionar artículos agrupados y usar «Desagrupar».
- La agrupación queda guardada en la base de datos local y sobrevive al cierre de la app.

## Base técnica
- Parte del proyecto 0.5.2.
- Room database pasa de versión 2 a 3 mediante migración que añade `sushiGroupId`; conserva las cuentas y artículos existentes.
- Android versionCode 25 / versionName 0.5.3.

## Compilación
Abrir la carpeta del proyecto en Android Studio y ejecutar **Build → Assemble Project**. Este paquete fue revisado estructuralmente, pero no compilado aquí; confirmar `BUILD SUCCESSFUL` en Android Studio antes de instalar.
