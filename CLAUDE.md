# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Proyecto
Backend del chat (`chat-reat-backend`): WebSocket/STOMP + REST. Java 21, Spring Boot 4.2.0, Maven Wrapper,
packaging jar, configuración en `src/main/resources/application.properties`.
- groupId `com.cesvasza.chat.claude.springboot`, artifactId `chat-reat-backend`.
- Paquete base `com.cesvasza.chat.claude.springboot.chatreatbackend.app` (clase principal `ChatReatBackendApplication`).
- El frontend está en `../chat-reat-frontend` (React + Vite, puerto 5173); en desarrollo Vite reenvía `/api` y
  `/ws` al backend (:8080), así que usa rutas relativas.

## Comandos
Windows (PowerShell) usa `.\mvnw.cmd`; en bash `./mvnw`.
- Ejecutar: `.\mvnw.cmd -DskipTests spring-boot:run`
- Compilar: `.\mvnw.cmd -q -DskipTests package`
- Todos los tests: `.\mvnw.cmd test`
- Una clase: `.\mvnw.cmd test -Dtest=ChatWebSocketIntegrationTest`
- Un método: `.\mvnw.cmd test "-Dtest=ChatWebSocketIntegrationTest#sendingWithoutJoiningReturnsPrivateError"`
- Base de datos: PostgreSQL en Supabase. Credenciales en `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` (variables de
  entorno o `.env` en la raíz, ignorado por git; plantilla en `.env.example`). Usar el *Session pooler*
  (`aws-1-us-east-2.pooler.supabase.com`, usuario `postgres.<ref>`): el host directo es solo IPv6.
- Health: `http://localhost:8080/actuator/health`.

## Arquitectura
- Capas: `models` → `repositories` → `services` → `controllers`; DTOs como `record` en `dtos`, conversión
  explícita en `mappers`; `exceptions` (`ResourceNotFoundException`, `ChatException`, `GlobalExceptionHandler`
  con `ProblemDetail` para REST); `config` (`WebSocketConfig`, `CorsConfig`).
- Dos tipos de estado:
  - `ChatMessage`: entidad JPA persistida en PostgreSQL (`ChatMessageService`). El esquema y los datos iniciales
    los crea Flyway (`src/main/resources/db/migration`, `V1__create_chat_messages.sql`); Hibernate solo valida
    (`ddl-auto=validate`). Cambios de esquema = nueva migración `V<n>__...sql`, nunca editar una aplicada.
    El SQL debe ser estándar para que corra también en H2.
  - `ConnectedUser`: `record` solo en memoria (no es entidad JPA), en un `ConcurrentHashMap` de
    `ConnectedUserService` indexado por id de sesión WebSocket.
- Flujo STOMP (broker simple en memoria, endpoint `/ws`; ver `WebSocketConfig`, `ChatWebSocketController`,
  `WebSocketEventListener`):
  - `/app/chat.join`: registra la sesión, guarda el username en los *session attributes* (`USERNAME_ATTR`),
    responde solo a ese cliente en `/user/queue/joined` y publica la lista en `/topic/users`. Los nombres son
    únicos sin distinguir mayúsculas. En el primer join de la sesión publica además un `ChatEventDto` `JOINED`
    en `/topic/events` ("Pedro se ha conectado al chat"); los textos se crean en `ChatEventService`.
  - `/app/chat.send`: el username sale de la sesión, nunca del payload; sin join previo lanza `ChatException`.
    El mensaje guardado se publica en `/topic/messages`.
  - `/app/chat.typing` (`TypingRequest { typing }`): exige join igual que `send` (`joinedUsername`) y reenvía
    `TypingDto { username, typing }` a `/topic/typing`. Sin estado en el servidor: la caducidad la hace el
    cliente (heartbeat cada ~3 s, caduca a los ~5 s).
  - Los errores de mensajería (`ChatException`, validación) se manejan con `@MessageExceptionHandler` y van
    privados a `/user/queue/errors`; `GlobalExceptionHandler` solo cubre REST.
  - `SessionDisconnectEvent` quita al usuario, republica `/topic/users` y publica un evento `LEFT` en
    `/topic/events`. Los eventos no se persisten.
  - `setPreserveReceiveOrder` / `setPreservePublishOrder` son intencionales: garantizan que las suscripciones
    del cliente estén activas antes de procesar su join. No quitarlos.
- REST (`ChatRestController`): `GET /api/messages` (últimos 50, del más antiguo al más reciente),
  `GET /api/users`.
- `sentAt` lo pone el servidor, truncado a milisegundos (precisión de `Date` en el frontend).
- Orígenes del frontend permitidos (WS y REST) en `app.cors.allowed-origins`.
- El contrato completo de destinos y payloads está en README.md: mantenerlo sincronizado si cambia.

## Tests
- Todos son `@SpringBootTest` completos con `@ActiveProfiles("test")`: H2 en memoria
  (`src/test/resources/application-test.properties`) con las mismas migraciones Flyway; no tocan Supabase. `ChatWebSocketIntegrationTest` levanta un puerto aleatorio y usa
  `WebSocketStompClient` + `JacksonJsonMessageConverter` (Jackson 3, el de Boot 4).

## Notas del repo
- `.claude/skills/spring-boot-best-practices-workspace/` contiene salidas de evals de la skill (tienda-api,
  inventario-app, crm-clientes): no son parte de esta app; exclúyelas de búsquedas y cambios.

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
