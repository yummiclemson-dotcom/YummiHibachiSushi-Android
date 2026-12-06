# Yummi Hibachi & Sushi — etapa 0.3.0

## Incluido en esta etapa
- Persistencia local Room para grupos de modificadores, extras, instrucciones rápidas y asignaciones.
- Migración de base de datos 1 → 2 sin borrar cuentas ni líneas de pedido existentes.
- Creación y activación/desactivación de grupos.
- Extras configurables con precio unitario y activación individual.
- Instrucciones rápidas configurables por grupo.
- Opción «Instrucciones especiales» desactivada inicialmente; al activarla y seleccionarla en el producto, permite comentario libre.
- Asignación de un grupo a una categoría Hibachi/Sushi y excepción individual por nombre exacto del producto.
- Selección de extras con cantidad, suma del costo al precio unitario de la línea y almacenamiento de los detalles elegidos.

## Cómo probar
1. Abrir «Más» → «Modificadores».
2. Crear un grupo, por ejemplo «Extras Hibachi».
3. Añadir extras y precios unitarios (ej. Extra Shrimp, 2.50).
4. Añadir instrucciones rápidas si se necesitan.
5. Activar «Instrucciones especiales» solo si se desea ofrecer esa opción.
6. Asignar el grupo a una categoría o a un producto escribiendo su nombre exactamente como aparece en el catálogo.
7. Volver a una mesa, abrir el menú y agregar ese producto: aparecerá la pantalla para elegir extras e instrucciones.

Las asignaciones por producto prevalecen sobre las asignaciones de categoría. Cada producto resuelve un único grupo. Los extras elegidos se guardan junto a la línea de cuenta; el precio unitario de la línea incluye los extras seleccionados.

## Pendiente de validación en dispositivo
Esta entrega es código fuente preparado para compilar en Android Studio. No se declara compilación ni prueba en dispositivo hasta que Android Studio confirme `BUILD SUCCESSFUL` y se instale la APK.
