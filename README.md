# EventoITCH

Plataforma web para la gestión de eventos del **Instituto Tecnológico de Chilpancingo** (TecNM).
Sistema monolítico con arquitectura **MVC**: Spring Boot + Spring MVC + Thymeleaf + Spring Data JPA + Spring Security + MySQL.

## Módulos
Usuarios, Autenticación (roles), Eventos, Categorías, Espacios, Agenda (sin fines de semana salvo días habilitados),
Inscripciones con lista de espera, Asistencia con código QR (ZXing), Constancias en PDF (OpenPDF), Notificaciones,
Clima (API Open-Meteo), Reportes con gráfica y PDF, y Solicitudes.

## Tecnologías
| Tecnología | Versión |
|---|---|
| Java (JDK) | 21 |
| Spring Boot | 4.1.1 |
| MySQL | 8.4 (local) / 8.3 (Docker) |
| Maven | incluido (`mvnw`) |
| Docker Desktop | 29 / Compose v5 |

## Estructura
```
src/main/java/itch/tspw
├── config        Configuración web (carpeta de imágenes)
├── controller    Controladores MVC
├── model         Entidades JPA
├── repository    Repositorios Spring Data JPA
├── security      DatabaseWebSecurity (Spring Security)
├── service/jpa   Servicios (interfaces e implementaciones)
└── util          Utilerías
src/main/resources
├── templates     Vistas Thymeleaf
└── static        CSS, JS, logos
database-scripts  Script SQL (tablas, llaves y datos de prueba)
```

## Ejecución local (STS)
1. Ejecutar `database-scripts/tspproyecto.sql` en MySQL.
2. En *Run Configurations → Environment* declarar:
   - `DB_URL` = `jdbc:mysql://localhost:3306/tspproyecto?useSSL=false&serverTimezone=America/Mexico_City&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true`
   - `DB_USER_NAME` = usuario de MySQL
   - `DB_PASSWORD` = contraseña de MySQL
3. Ejecutar y abrir `http://localhost:9091`

## Ejecución con Docker
```
mvnw clean install -DDB_URL="jdbc:mysql://localhost:3306/tspproyecto?serverTimezone=America/Mexico_City&allowPublicKeyRetrieval=true&useSSL=false" -DDB_USER_NAME="root" -DDB_PASSWORD="<contraseña>"
docker-compose build
docker-compose up
```
La aplicación queda en `http://localhost:9091` y MySQL del contenedor en el puerto `3307`.

## Autor
Marcos Daniel Carbajal Rendón — Semestre Agosto-Diciembre 2026
