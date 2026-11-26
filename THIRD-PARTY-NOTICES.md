# Componentes de terceros — EduTrack backend

EduTrack (todos los derechos reservados, ver `LICENSE`) utiliza las siguientes bibliotecas de código abierto.
Cada una se rige por su propia licencia; no forman parte de la obra del autor.

| Componente | Uso en EduTrack | Licencia |
|---|---|---|
| Spring Boot y Spring Framework (web, data JPA, security, websocket, mail, validation, actuator, aspectj) | Base de la API REST | Apache 2.0 |
| Hibernate ORM (vía Spring Data JPA) | Persistencia | Apache 2.0 |
| Flyway (`flyway-mysql`) | Migraciones de la base de datos | Apache 2.0 |
| MySQL Connector/J | Controlador JDBC | GPL 2.0 con Universal FOSS Exception |
| JJWT (`io.jsonwebtoken`) | Tokens JWT | Apache 2.0 |
| Micrometer (`micrometer-registry-prometheus`) | Métricas | Apache 2.0 |
| springdoc-openapi | Documentación de la API (solo desarrollo) | Apache 2.0 |
| OpenPDF | Constancias en PDF | LGPL 2.1 / MPL 2.0 |
| Apache POI (`poi-ooxml`) | Reportes en Excel | Apache 2.0 |
| ZXing (`core`) | Códigos QR de verificación | Apache 2.0 |
| Cloudinary Java SDK | Subida de archivos | MIT |
| Google API Client | Verificación del inicio de sesión con Google | Apache 2.0 |
| Project Lombok | Generación de código en compilación | MIT |
| ArchUnit, JUnit, Spring Test (solo pruebas) | Pruebas automatizadas | Apache 2.0 / EPL 2.0 |

## Servicios externos

EduTrack consume estos servicios según los términos de uso de cada proveedor: Google Gemini API y Google
Identity Services (Google LLC), Cloudinary, Brevo, Aiven (MySQL), Render, Vercel, GitHub Actions y UptimeRobot.
Sus marcas pertenecen a sus respectivos titulares.
