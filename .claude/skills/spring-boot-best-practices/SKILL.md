---
name: spring-boot-best-practices
description: Genera y mantiene proyectos Spring Boot (Java 21, Spring Boot 4.x, Maven Wrapper, application.properties) con arquitectura en capas controller -> service -> repository, entidades en models, DTOs como record y Mapper explícito; y monolitos Spring Web con Thymeleaf + Tailwind. Úsala siempre que el usuario pida crear una API básica / REST / CRUD con Spring Boot, iniciar un proyecto o monolito Spring Web, o crear, agregar o modificar una entity, repository, service, controller, DTO o mapper en un proyecto Spring, aunque no mencione esta skill ni diga "best practices" (p. ej. "agrega una entidad Cliente", "crea el endpoint de pedidos", "hazme un backend spring para productos").
---

# Spring Boot best practices

Builds Spring Boot projects with one consistent, layered shape so every resource looks the same and every
layer has a single job. These are the user's team conventions: follow them unless the user explicitly asks
for something different in the current request.

## Conventions at a glance
- Java **21**, Spring Boot **newest GA ≥ 4.0.6**, **Maven** with the **Maven Wrapper**, packaging **jar**.
- Configuration in **`application.properties`** only (no YAML).
- groupId `com.cesvasza.chat.claude.springboot`; artifactId = the project directory name.
- Base package `com.cesvasza.chat.claude.springboot.<segment>.app`, where `<segment>` is the artifactId
  lowercased with non-alphanumerics removed (`chat-reat-backend` -> `chatreatbackend`), because `-` is not
  legal in a Java package.
- Dependencies: webmvc, validation, data-jpa, h2 (+ h2console), devtools, actuator (+ thymeleaf for UI).
- Packages: `models`, `dtos`, `mappers`, `repositories`, `services`, `controllers` (+ `exceptions`).
- Run with `./mvnw -DskipTests spring-boot:run` (Windows: `.\mvnw.cmd -DskipTests spring-boot:run`).

Details and the reasons behind each choice are in `references/project-setup.md`.

## Decide which flow applies
1. **New project** — the directory has no `pom.xml`: follow *Flow A*.
2. **Existing project** — there is a `pom.xml`: follow *Flow B*. Find the base package from the
   `@SpringBootApplication` class and keep using it, even if it differs from the convention (renaming a
   live project's packages is the user's call, not yours; mention the difference instead).

Then, in both cases, register the skill in `CLAUDE.md` (see the last section).

## Flow A — new project
1. Run the scaffold script from the project root (it never overwrites existing files):
   ```bash
   python <skill-dir>/scripts/scaffold.py --dir . [--ui] [--description "..."]
   ```
   - `--ui` when the user wants a monolith / web pages / views / Thymeleaf; omit it for a REST API.
     It also adds the Thymeleaf layout, fragments, `index.html` and `controllers/web/HomeController`.
   - Files that already exist (e.g. `.gitignore`) are skipped and listed in `skippedExisting`; merge what
     is missing into them by hand instead of overwriting.
   - It looks up the newest Spring Boot GA on Maven Central (falls back to 4.2.0 offline) and prints a JSON
     summary with the artifactId, base package, Boot version and created files. Read it and use those values.
   - `--artifact-id` only if the user names the project differently from the directory.
   - No Python? Build the same files by hand from `assets/` following `references/project-setup.md`.
2. Add the resources the user asked for (e.g. "API de productos" -> `Product`), one full vertical slice each,
   following `references/layers.md`. Add the `exceptions` package with the first resource. If the user only
   asked for the base structure, stop after step 1 (the empty layer packages already exist).
3. For UI projects also follow `references/thymeleaf-ui.md`: REST controllers in `controllers/api`, view
   controllers in `controllers/web`, one templates folder per resource, link it in the navbar.
4. Verify with `./mvnw -q -DskipTests package` (or `.\mvnw.cmd` on Windows). Fix every compilation error
   before reporting. If the user asked to start it, use `./mvnw -DskipTests spring-boot:run`.

## Flow B — add or modify an entity / repository / service / controller
Work on the whole vertical slice even if the user names only one layer, because a field added to the entity
but not to the DTO and mapper silently disappears from the API. Read the existing classes of that resource
first and match their style. Use `references/layers.md` as the template and its checklist at the end.
Then compile with the wrapper.

## Layer rules (why they matter)
- **models** — JPA `@Entity` classes. They are the persistence model and never leave the service layer, so
  schema changes and lazy relations cannot leak into the API.
- **dtos** — one `record` per resource used as **both request and response**. Exclude sensitive and
  server-managed fields: `password` (or any secret/hash/token), `createdAt`, `updatedAt`, `created_at`,
  `updated_at`, `create_at`, `update_at`. Put Bean Validation annotations on its components.
  If an endpoint truly must receive a secret (user registration), add a separate input record just for it
  and keep the shared DTO clean.
- **mappers** — a `@Component` per resource with `toDto(entity)` (entity -> dto) and `toEntity(dto)`
  (dto -> entity), plus `updateEntity(dto, entity)` for updates. Explicit code makes it obvious which fields
  cross the boundary; no mapping libraries unless the user asks.
- **repositories** — interfaces extending `JpaRepository<Entity, Id>`; no implementation classes.
- **services** — business logic and transactions (`@Transactional(readOnly = true)` on the class,
  `@Transactional` on writes); they orchestrate repositories, convert with the mapper and return DTOs only.
  Missing records throw `ResourceNotFoundException`.
- **controllers** — only REST endpoints: validate input with `@Valid`, delegate to a service, return DTOs
  with proper status codes (`201` + `Location`, `204`). Never inject repositories or expose entities.
- Constructor injection everywhere; errors as `ProblemDetail` via a `@RestControllerAdvice` scoped to the
  REST controllers package.

## Web UI (Spring Web monolith)
Use Thymeleaf with one shared layout and Tailwind CSS: `templates/layouts/base.html` (semantic `header`,
centered `main`, `footer`), `templates/fragments/header.html` (header + navbar) and
`templates/fragments/footer.html`. Pages plug into the layout with
`th:replace="~{layouts/base :: layout(~{::title}, ~{::section})}"`. Full verified example in
`references/thymeleaf-ui.md`.

## Register the skill in CLAUDE.md
Create `CLAUDE.md` at the **project root, next to `pom.xml`** (never under `src/`) if it does not exist;
otherwise update it without removing anything.
Make sure it contains these two sections (merge with existing entries instead of duplicating them):

```markdown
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
```

## Report to the user
Finish with: artifactId, base package, Spring Boot version, the resources/endpoints created (method + path),
whether the build compiled, and the run command `./mvnw -DskipTests spring-boot:run`.
