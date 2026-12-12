# EDUcore_Final
Sistema diseñado para el uso en ámbito educativo (Jardin, Primario y Secundario) el cual va dirigido a personal docente , tutores, y alumnos

## Arranque local en Windows

Usá Java 21 y MySQL 8. El perfil `local` carga `backend/.env` como archivo
de propiedades (`CLAVE=valor`). Configurá `EDUCORE_DB_USER` y
`EDUCORE_DB_PASSWORD` con las credenciales de tu MySQL. Para provisionar
el primer director usá `EDUCORE_DIRECTOR_EMAIL` y
`EDUCORE_DIRECTOR_PASSWORD`. Si la escuela ya tiene dirección activa, se
conservan sus cuentas y contraseñas. El arranque requiere al menos una cuenta
de director activa por institución. Si falta el primer director y hay varias
escuelas, indicá la institución con `EDUCORE_DIRECTOR_TENANT_ID`.

Desde el directorio de este repositorio, con MySQL disponible en el puerto 3306:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Si vas a levantar MySQL con Docker en lugar del servicio local, ejecutá
`docker compose --env-file backend/.env up -d mysql` desde la raíz. Ese
servicio configura el usuario `root`.

En el repositorio Angular ejecutá `npm ci` y `npm start`. El proxy local
deriva las llamadas de la API a Spring en el puerto 8080.

## Alta de Primaria o Secundaria

Cada nivel se registra como una institución independiente y usa los mismos
módulos de gestión que Jardín. Para darla de alta, configurá temporalmente
`EDUCORE_BOOTSTRAP_SCHOOL_NAME`, `EDUCORE_BOOTSTRAP_SCHOOL_SLUG` y
`EDUCORE_BOOTSTRAP_EDUCATION_LEVEL` (`PRIMARIA` o `SECUNDARIA`) junto con el
correo y la contraseña del primer director. Dejá sin configurar
`EDUCORE_DIRECTOR_TENANT_ID` para esta operación. El slug identifica a la
institución y repetir el arranque con el mismo slug conserva su director.
Quitá las variables de alta temporal una vez creada la institución.

Al iniciar sesión, elegí la institución correspondiente. En **Aulas y
horarios**, el botón de aulas predeterminadas propone seis grados para Primaria
o seis años para Secundaria, con turno mañana y tarde. Las edades iniciales son
configurables en el gestor de aulas.

## Espacios de aula

En Primaria y Secundaria, desde **Personal**, asigná a un docente un aula, su turno y una materia del
Gestor de materias. El espacio aparece en el menú **Espacios de aula** para
el ciclo vigente. Los docentes asignados pueden crear carpetas y subcarpetas
y publicar tareas, avisos y materiales con texto, un enlace y un adjunto
de hasta 5 MB.

Las tareas pueden tener una fecha límite a las 23:59, hora argentina. El
estado indica si la tarea está pendiente, no entregada, entregada o
entregada fuera de tiempo. El alumno puede enviar texto o un archivo y
reemplazar su entrega hasta la corrección. El docente puede dejar un
comentario, una nota de 0 a 10, o ambos. Cada tutor ve las entregas y
correcciones de los alumnos que tiene vinculados.

Jardín usa **Comunicados** para los avisos por aula.

Los espacios requieren las migraciones V6 a V8, según las que ya tenga
aplicadas la instalación. Si Flyway está deshabilitado, aplicá las
migraciones pendientes en orden antes de habilitar el campus. Los avisos
y tareas que ya existían aparecen en el inicio de su materia.

## Cuentas de alumnos

En Primaria y Secundaria, el alta de matrícula deja una cuenta pendiente.
El tutor principal entra a **Mis estudiantes → Cuenta del alumno** y pide
un código para su correo. Con ese código, el alumno elige su contraseña.
En el inicio de sesión, el alumno elige **Ingresar como alumno con DNI**.
La recuperación usa el mismo circuito del tutor principal. Desde **Mi
cuenta**, el alumno puede verificar un correo personal opcional.

Este flujo usa el servicio de verificación por Gmail y la migración aditiva
`V7__student_accounts.sql`. Las instalaciones locales con Flyway deshabilitado
requieren aplicar V7 mediante su procedimiento de actualización del esquema.

## Calendario y asistencia

En Primaria y Secundaria, cargá los horarios con una materia y un docente
asignados al curso. Desde la semana se puede suspender una clase o cambiar
su hora para una fecha específica. La vista también muestra eventos
escolares y fechas de entrega del campus.
Los cambios semanales rigen desde hoy, o desde el inicio del ciclo si todavía
no empezó. Las fechas anteriores mantienen el horario que tuvieron.

**Asistencia** admite presente, media falta y falta completa. El límite y
el cómputo de faltas justificadas se configuran por institución y ciclo.
Dirección y Preceptoría pueden registrar y corregir la lista. Dirección
configura la regla. Administración consulta el registro de la escuela,
los docentes ven sus cursos, y cada alumno y tutor ve los registros que le
corresponden.

Para probarlo, usá un esquema aislado con la migración
`V12__class_schedule_validity.sql` y sus migraciones anteriores.
La matrícula por fecha se registra desde la migración. La asistencia que ya
estaba guardada sigue disponible, y los ciclos anteriores son de solo
lectura para Dirección, Administración, Preceptoría, alumnos y tutores.
En el campus, un docente de un solo turno debe tener un aula propia para ese
turno. Las aulas combinadas requieren una asignación del docente en ambos.

## Instalación manual y datos de ejemplo

Los dos archivos manuales están en `backend/src/main/resources/db/migration/`.
En MySQL Workbench, pegá y ejecutá cada archivo completo en este orden:

1. `01_crear_tablas.sql` crea el esquema `educore_sge` y su estructura hasta V12.
2. `02_cargar_ejemplos.sql` es opcional. Carga Jardín, Primario y Secundario Once Unidos,
   sus directores y cuentas, y ejemplos de los módulos. Las credenciales de
   demostración figuran al comienzo del archivo. Ejecutalo una sola vez sobre
   las tablas vacías.

Para iniciar el backend con ese esquema manual, configurá `SPRING_DATASOURCE_URL`
para que apunte a `educore_sge` y ejecutalo con `SPRING_FLYWAY_ENABLED=false`.
Las instalaciones administradas por Flyway usan las migraciones de la
subcarpeta `db/migration/flyway/`.

## Notas y boletín

En Primaria y Secundaria, Dirección o Administración crean los períodos.
Los docentes eligen curso, turno y materia asignada. Pueden registrar
evaluaciones con notas de 0 a 10 o incorporar tareas de Espacios de aula.
Las notas pendientes quedan fuera del promedio simple.

Dirección y Administración pueden publicar el boletín individual o el
curso completo. La publicación guarda las notas y observaciones de ese
momento en una versión consultable por el alumno y sus tutores vinculados.
Preceptoría consulta el avance por materia. El módulo usa la migración
`V10__gradebook_and_report_cards.sql`.

## Traspaso de dirección principal

Desde **Personal**, abrí la ficha de otro director activo como director
principal. Elegí **Delegar dirección principal**, revisá el nombre y el
correo del sucesor, escribí **CONFIRMAR** y pulsá **Confirmar traspaso**.
La dirección saliente conserva su cuenta. Después del traspaso, otro director
puede gestionar su baja.

Desde V14 las delegaciones se guardan en MySQL en leadership_changes. Si aún no hay una designación guardada en MySQL, el sistema consulta la carpeta anterior. Consultá la [guía de actualización y pruebas](docs/estabilizacion.md).

Incluí la carpeta `${user.home}/.educore/directorship` en el respaldo de la
instalación. Podés configurar otra ubicación con
`educore.directorship.directory`. Si hay varios directores y se pierde la
designación, restaurá la última copia válida del archivo de esa escuela con
el backend detenido. Si no hay un respaldo válido, la recuperación requiere
una intervención de mantenimiento autorizada, con registro de quién aprobó
la designación y de la cuenta activa de la escuela que se designó.

## Pruebas del backend

`.\mvnw.cmd test` ejecuta las pruebas sin dependencias externas. Para incluir
la prueba de arranque y migraciones con MySQL, levantá una base de pruebas
independiente y habilitala explícitamente. Desde la raíz de este repositorio:

```powershell
docker compose -f docker-compose.test.yml up -d --wait mysql
cd backend
$env:EDUCORE_MYSQL_INTEGRATION = 'true'
.\mvnw.cmd test
```
