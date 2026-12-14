# chat-reat-backend

Backend del chat en Spring Boot 4.2 / Java 21 / Maven. Se construye paso a paso.

## Ejecutar

```powershell
.\mvnw.cmd -DskipTests spring-boot:run
```

- Health: http://localhost:8080/actuator/health
- Consola H2: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:chatreatbackend`, usuario `sa`, sin contraseña)

Compilar: `.\mvnw.cmd -q -DskipTests package` · Tests: `.\mvnw.cmd test`

## Estructura

Paquete base `com.cesvasza.chat.claude.springboot.chatreatbackend.app`:

| Paquete | Contenido |
|---|---|
| `models` | Entidades JPA |
| `dtos` | DTOs (records) |
| `mappers` | Conversión entidad ↔ DTO |
| `repositories` | Repositorios Spring Data JPA |
| `services` | Lógica de negocio y transacciones |
| `controllers` | Controladores REST |
| `exceptions` | Excepciones de dominio y manejo global de errores |
| `config` | Configuración (broker, CORS) — vacío por ahora |

## Hoja de ruta

1. Estructura base del proyecto ✅
2. Dominio del chat (usuarios, salas, mensajes)
3. Broker de mensajería
4. Integración con el frontend (CORS, endpoints / WebSocket)
