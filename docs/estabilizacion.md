# EduCore · Estabilización

Usá los dos repositorios en la rama estabilizacionEduCore. Abrí backend/pom.xml en IntelliJ y la raíz de Angular en el editor. Requiere Java 21, MySQL 8 y Node 24. Las configuraciones locales, los secretos y los directorios de adjuntos se mantienen fuera de Git.

## Actualización segura

1. Detené las escrituras. Conservá el código anterior, el directorio de adjuntos y la carpeta de designaciones de Dirección. Generá un respaldo de MySQL, guardalo cifrado fuera del repositorio y comprobá que se pueda restaurar en un servidor aislado. Ejemplo para una cuenta de respaldo configurada localmente.

```sh
mysqldump --login-path=educore --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob --routines --triggers --result-file=educore-respaldo.sql educore_sge
```

2. Sobre la copia, revisá legajos y escuelas sin dirección. Estas consultas solo leen datos.

```sql
SELECT tenant_id, LOWER(TRIM(legajo_number)) AS legajo, COUNT(*) AS cantidad
FROM students
GROUP BY tenant_id, LOWER(TRIM(legajo_number))
HAVING legajo IS NULL OR legajo = '' OR COUNT(*) > 1;

SELECT t.id FROM tenants t LEFT JOIN auth_users u
 ON u.tenant_id=t.id AND u.role='DIRECTOR' AND u.enabled=1
GROUP BY t.id HAVING COUNT(u.id)=0;
```

3. Resolvé los casos con la institución antes de actualizar. Validá el historial de Flyway y aplicá en la copia las migraciones pendientes hasta V17. Si la instalación es manual, verificá la versión del esquema y aplicá en orden solo los scripts que falten. Para una base con V15 corresponden V16 y V17, en ese orden. Si ya tiene V16, aplicá únicamente V17. MySQL puede confirmar cambios DDL por separado. Si falla, recuperá la copia anterior antes de volver a intentar.
4. Una instalación **vacía** puede usar Flyway desde cero o el archivo 01_crear_tablas.sql con Flyway desactivado. No combines ambos métodos. El archivo 02_cargar_ejemplos.sql es exclusivo de demostración. Deshabilitá Gmail en las pruebas.
5. Verificá el acceso de Dirección, la descarga de adjuntos, los legajos y la separación entre escuelas. Si falla, detené el servicio, restaurá en conjunto archivos, base y código anteriores y repetí las comprobaciones antes de aceptar escrituras.

## Pruebas de aceptación

- Dirección debe poder consultar la auditoría de su institución. Solo el historial de publicaciones conserva el detalle de las ediciones. La auditoría general registra operaciones exitosas fuera de auth y public después de atender la petición. Puede haber huecos si falla esa escritura.
- Docencia puede guardar un borrador privado por carpeta y materia. Reemplazarlo requiere confirmación. Se conserva tras publicar y no incluye adjuntos.
- Alumnado y tutoría deben consultar sus horarios y boletines publicados. Revisá en vista previa que el PDF incluya solo el informe seleccionado. El aviso de asistencia se activa desde el 80 % del límite.
- Probá dos sesiones de la misma cuenta y cerrá las demás desde la campana. Comprobá que la sesión actual siga operativa.
- Para un piloto, usá datos ficticios y una cuenta de cada rol por nivel. Registrá tiempo, resultado, navegador y pasos de reproducción. Frená el despliegue ante acceso indebido, pérdida de datos o resultados académicos inconsistentes.

Desde backend, después de empaquetar con Maven, ejecutá node qa/campus.cjs solo en un servidor MySQL descartable en 127.0.0.1 puerto 3306. El script usa la cuenta root de prueba mediante MYSQL_PWD y las herramientas mysql y mysqldump del PATH. Crea dos esquemas aleatorios, ejecuta los SQL de ejemplo, prueba la API y compara las tablas y los recuentos restaurados. No verifica el contenido de cada fila ni los adjuntos externos. El flujo de GitHub Actions configura el entorno de prueba.

## Cierre de notas y reportes

En Notas y boletín, seleccioná período, aula y turno. En Boletines, Dirección o Administración puede publicar avances provisorios. El cierre requiere calificaciones en todas las materias y sin evaluaciones pendientes para todos los estudiantes activos del curso. El filtro por nombre solo cambia la vista. Confirmar el cierre publica una nueva versión definitiva de todo el curso, incluso si se había publicado un avance. La versión queda guardada en MySQL y se conserva ante traslados.

Para corregir, reabrí desde el curso de origen y registrá el motivo. La versión anterior queda en la base. La familia sigue viendo la última publicación, ahora provisoria, hasta una nueva publicación o cierre. El historial distingue cierre y reapertura. El cierre se realiza por curso completo y también bloquea las entregas y correcciones de las tareas vinculadas.

El botón de estadísticas junto a la campana muestra el ciclo activo. El reporte de cuotas cuenta conceptos, sin calcular montos. Incluye matrícula y marzo a diciembre. Al día excluye a quien tenga conceptos pendientes o vencidos. La impresión respeta los filtros. Las faltas registradas incluyen las justificadas y pueden diferir del total computable del módulo Asistencia.

## Ediciones simultáneas

Actualizá el backend y Angular juntos. La migración V16 agrega payment_revision a student_fees con valor inicial cero. No modifica importes ni estados de pago. Las pestañas con la aplicación anterior deben actualizarse antes de editar.

- V17 agrega edit_version a students, institution_staff, tutors y school_profiles. Si instalás desde 01_crear_tablas.sql las columnas ya están incluidas. Evitá ejecutar dos veces el mismo ALTER TABLE.
- Enviá el editVersion obtenido al abrir la ficha. La comparación abarca la ficha completa, incluidas las ediciones desde Mi perfil. El error STALE_RECORD permite actualizar la página o cancelar para copiar lo escrito. Una solicitud institucional pendiente anterior a V17 debe rechazarse y volver a cargarse con la versión actual. Los cambios SQL manuales deben incrementar edit_version para que los formularios abiertos detecten la modificación.
- Un cambio en la misma cuota invalida la revisión anterior. Meses distintos se pueden guardar independientemente. Ante conflicto, se rechaza el lote entero.
- Notas y observaciones comparan el valor visto al abrir la planilla. Quitar una evaluación requiere la versión de sus notas. La publicación y el cierre comparan los borradores revisados con los actuales, incluidas las versiones publicadas.
- Las entregas y correcciones comparan las fechas de envío y revisión. Al recibir un conflicto, copiá cualquier texto que quieras conservar antes de cerrar la ventana.
- Un HTTP 409 requiere revisar los cambios actuales. No reintentes automáticamente con los valores de la otra sesión.
