# CLAUDE.md

Backend del chat (`chat-reat-backend`) en Spring Boot. Se construye paso a paso: por ahora solo existe la
estructura base; el broker de mensajería y la integración con el frontend del chat se agregarán más adelante.

## Proyecto
- Java 21, Spring Boot 4.2.0, Maven con Maven Wrapper, packaging jar, configuración en
  `src/main/resources/application.properties`.
- groupId `com.cesvasza.chat.claude.springboot`, artifactId `chat-reat-backend`.
- Paquete base `com.cesvasza.chat.claude.springboot.chatreatbackend.app`
  (clase principal `ChatReatBackendApplication`).
- Capas: `models` (entidades JPA), `dtos` (records), `mappers`, `repositories`, `services`, `controllers` (REST),
  `exceptions` (`ResourceNotFoundException`, `ChatException`, `GlobalExceptionHandler` con `ProblemDetail`)
  y `config` (`WebSocketConfig`, `CorsConfig`).
- Chat: WebSocket + STOMP con broker simple en memoria. Endpoint `/ws`; el cliente envía a `/app/chat.join`
  y `/app/chat.send`, se suscribe a `/topic/messages`, `/topic/users` y `/user/queue/errors`. REST:
  `GET /api/messages`, `GET /api/users`. Mensajes (`ChatMessage`) en H2; usuarios conectados en memoria
  (`ConnectedUserService`). Orígenes del frontend en `app.cors.allowed-origins`. Contrato completo en README.md.
- Base de datos H2 en memoria; consola en `http://localhost:8080/h2-console`; health en
  `http://localhost:8080/actuator/health`.
- Ejecutar: `./mvnw -DskipTests spring-boot:run` (Windows: `.\mvnw.cmd -DskipTests spring-boot:run`).
- Compilar: `./mvnw -q -DskipTests package`; tests: `./mvnw test`.

## Available skills
- `spring-boot-best-practices` (`.claude/skills/spring-boot-best-practices/`): genera y mantiene proyectos
  Spring Boot 4 / Java 21 / Maven Wrapper con capas models, dtos (record), mappers, repositories, services,
  controllers y vistas Thymeleaf + Tailwind para monolitos.

## Skill trigger rules
- Usa `spring-boot-best-practices` cuando el usuario pida crear una API básica con Spring Boot o un monolito
  Spring Web.
- Usa `spring-boot-best-practices` cuando el usuario pida crear, agregar o modificar una entity, repository,
  service, controller, DTO o mapper de Spring.
- Para ejecutar la app localmente usa `./mvnw -DskipTests spring-boot:run`
  (Windows: `.\mvnw.cmd -DskipTests spring-boot:run`).
