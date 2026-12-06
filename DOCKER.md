# Ejecutar los microservicios con Docker

El proyecto usa Docker Compose para levantar Eureka, el API Gateway, seis microservicios y MySQL. Cada servicio Java se construye desde el `Dockerfile` de la raíz y selecciona su módulo Maven mediante el argumento `SERVICE`.

## Requisitos

- Docker Desktop con Docker Compose v2.
- Un archivo `.env` en la raíz, creado a partir de `.env.example`.

Reemplaza los valores de contraseñas y `JWT_SECRET` por valores únicos antes de iniciar. No subas `.env` al repositorio.

## Iniciar

Desde la raíz del proyecto, en PowerShell:

```powershell
Copy-Item .env.example .env
# Edita .env y define contraseñas y JWT_SECRET.
docker compose up --build -d
docker compose ps
```

El Gateway queda disponible en `http://localhost:8090`; el panel de Eureka, en `http://localhost:8761`. MySQL escucha en `localhost:3307` para herramientas del host y en `mysql:3306` dentro de Compose.

Los servicios backend no publican sus puertos al host. Se comunican por el DNS interno de Compose y se registran en Eureka usando sus IPs de contenedor.

## Bases de datos y persistencia

Al inicializar MySQL por primera vez, el script `docker/mysql/init/01-create-databases.sh` crea una base independiente para cada servicio con persistencia JPA. El volumen `mysql_data` conserva los datos entre reinicios.

Los perfiles Docker permiten la recuperación de la clave pública de MySQL para autenticarse dentro de la red de desarrollo de Compose. No uses esta configuración sin TLS en un entorno de producción.

Los scripts de inicialización de la imagen oficial de MySQL solo se ejecutan cuando el directorio de datos está vacío. Si el volumen ya se inicializó, los cambios posteriores al script no se aplican automáticamente.

## Operaciones útiles

```powershell
docker compose logs -f api-gateway
docker compose logs -f auth
docker compose down
```

`docker compose down` conserva el volumen de MySQL. Para borrar datos de desarrollo, elimina explícitamente el volumen `mysql_data` con `docker compose down -v`.

La configuración local existente sigue usando `localhost`. Los archivos `application-docker.properties` y `application-docker.yml` sustituyen esos destinos por los nombres de servicio dentro de la red de Compose.
