# EduTrack — Backend

API REST para el Sistema de Gestión de Prácticas Preprofesionales.

## Stack
- Java 17 + Spring Boot 3.3
- Spring Security + JWT
- Spring Data JPA + MySQL (Railway)
- Flyway (migraciones)
- Cloudinary (documentos)
- JavaMail SMTP (notificaciones)
- Swagger/OpenAPI
- Apache POI (reportes Excel)

## Instalación local
```bash
cp .env.example .env
# edita .env con tus credenciales
mvn clean install -DskipTests
mvn spring-boot:run
```

## Documentación API
Una vez corriendo: http://localhost:8080/swagger-ui.html

## Despliegue Railway
Variables de entorno a configurar en Railway:
DB_URL, DB_USER, DB_PASSWORD, JWT_SECRET,
CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET,
MAIL_USERNAME, MAIL_PASSWORD
