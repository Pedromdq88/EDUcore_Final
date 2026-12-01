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

## Traspaso de dirección principal

Desde **Personal**, abrí la ficha de otro director activo como director
principal. Elegí **Delegar dirección principal**, revisá el nombre y el
correo del sucesor, escribí **CONFIRMAR** y pulsá **Confirmar traspaso**.
La dirección saliente conserva su cuenta. Después del traspaso, otro director
puede gestionar su baja.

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
