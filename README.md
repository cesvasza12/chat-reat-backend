# chat-reat-backend

Backend del chat en Spring Boot 4.2 / Java 21 / Maven. Se construye paso a paso.

## Ejecutar

```powershell
.\mvnw.cmd -DskipTests spring-boot:run
```

- Health: http://localhost:8080/actuator/health

### Base de datos (PostgreSQL en Supabase)

Las credenciales se leen de variables de entorno `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, o de un archivo
`.env` en la raíz (no se sube a git). Copia `.env.example` como `.env` y rellénalo con la conexión
*Session pooler* de Supabase (Connect → JDBC); el host directo `db.<ref>.supabase.co` es solo IPv6:

```properties
DB_URL=jdbc:postgresql://aws-1-us-east-2.pooler.supabase.com:5432/postgres?sslmode=require
DB_USERNAME=postgres.<project-ref>
DB_PASSWORD=tu-contraseña
```

El `.env` se lee como `.properties`: escribe `\\` para una barra invertida en la contraseña.

El esquema lo crea **Flyway** al arrancar (`src/main/resources/db/migration`): `V1__create_chat_messages.sql`
crea la tabla `chat_messages` y la puebla con mensajes de ejemplo. Se aplica una sola vez (queda registrada en
`flyway_schema_history`), así que el seed no se duplica. Hibernate solo valida (`ddl-auto=validate`). Para
cambiar el esquema, añade una nueva migración `V2__...sql`; no edites las ya aplicadas.

Los tests usan H2 en memoria (perfil `test`, `src/test/resources/application-test.properties`) con las mismas
migraciones, así que no tocan Supabase.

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
| `config` | `WebSocketConfig` (broker STOMP) y `CorsConfig` |

## Chat en tiempo real (WebSocket + STOMP)

El backend actúa como broker: recibe mensajes del frontend, los guarda en PostgreSQL (Supabase) y los reenvía a todos los
usuarios conectados. Los usuarios conectados se guardan solo en memoria.

| Tipo | Destino | Payload |
|---|---|---|
| Conexión | `ws://localhost:8080/ws` | — |
| SEND (unirse) | `/app/chat.join` | `{ "username": "ana" }` |
| SEND (mensaje) | `/app/chat.send` | `{ "content": "hola" }` (el username sale de la sesión) |
| SEND (escribiendo) | `/app/chat.typing` | `{ "typing": true }` mientras escribe, `{ "typing": false }` al parar (requiere join) |
| SUBSCRIBE | `/topic/messages` | `{ id, username, content, sentAt }` |
| SUBSCRIBE | `/topic/users` | `[{ username, connectedAt }]` |
| SUBSCRIBE | `/topic/typing` | `{ username, typing }` (p. ej. "Pedro está escribiendo…"; también le llega al emisor) |
| SUBSCRIBE | `/topic/events` | `{ type: "JOINED" \| "LEFT", username, message, occurredAt }` (p. ej. `"Pedro se ha conectado al chat"`) |
| SUBSCRIBE | `/user/queue/joined` | `{ username, connectedAt }` (confirmación del join, solo para ese cliente) |
| SUBSCRIBE | `/user/queue/errors` | `{ "error": "..." }` (solo para el cliente que lo provocó) |
| GET | `/api/messages` | últimos 50 mensajes, del más antiguo al más reciente |
| GET | `/api/users` | usuarios conectados |

- `sentAt` lo pone el servidor (ISO-8601, UTC).
- Al cerrar la conexión el usuario se quita y se publica la nueva lista en `/topic/users`.
- Cada entrada (primer join de la sesión) y cada salida se anuncian en `/topic/events`. Los avisos no se
  guardan: solo los reciben los clientes conectados en ese momento.
- El estado "escribiendo" no se guarda en el servidor. El cliente reenvía `typing: true` cada pocos segundos
  mientras escribe y quien lo recibe lo hace caducar si deja de llegar (así un `false` perdido o una
  desconexión no deja el aviso colgado).
- Orígenes permitidos del frontend: `app.cors.allowed-origins` en `application.properties`
  (por defecto `http://localhost:5173,http://localhost:3000`).

Ejemplo con `@stomp/stompjs`:

```js
const client = new Client({ brokerURL: 'ws://localhost:8080/ws' });
client.onConnect = () => {
  client.subscribe('/topic/messages', m => console.log(JSON.parse(m.body)));
  client.subscribe('/topic/users', m => console.log(JSON.parse(m.body)));
  client.subscribe('/user/queue/errors', m => console.error(JSON.parse(m.body)));
  client.publish({ destination: '/app/chat.join', body: JSON.stringify({ username: 'ana' }) });
  client.publish({ destination: '/app/chat.send', body: JSON.stringify({ content: 'hola' }) });
};
client.activate();
```

## Ejecutar con el frontend

El frontend está en `../chat-reat-frontend` (React + Vite). En desarrollo, Vite reenvía `/api` y `/ws`
al backend (proxy en su `vite.config.js`), así que el frontend usa rutas relativas.

1. Backend (puerto 8080): `.\mvnw.cmd -DskipTests spring-boot:run`
2. Frontend (puerto 5173), en `../chat-reat-frontend`: `npm install` (solo la primera vez) y `npm run dev`
3. Abrir http://localhost:5173 en dos pestañas, conectarse con nombres distintos y chatear.

## Hoja de ruta

1. Estructura base del proyecto ✅
2. Broker de mensajes: mensajes en H2, usuarios conectados, WebSocket/STOMP y REST ✅
3. Integración con el frontend del chat ✅
4. Migración a PostgreSQL (Supabase) con Flyway y datos iniciales ✅
