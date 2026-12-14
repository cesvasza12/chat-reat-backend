# Thymeleaf + Tailwind UI (Spring Web monolith)

Use this when the user asks for web pages / views / a monolith with Spring Web. A pure REST API needs none of it.
`scripts/scaffold.py --ui` already creates the dependency, the layout, both fragments, `index.html` and a
`HomeController`. For an existing project without UI, add `spring-boot-starter-thymeleaf` (and
`spring-boot-starter-thymeleaf-test`, scope test) to the pom and copy the files from `assets/thymeleaf/`
(replace `{{appTitle}}`).

## Structure
```
src/main/resources/
├── templates/
│   ├── layouts/base.html        # <html> shell: head, Tailwind, header, centered <main>, footer
│   ├── fragments/header.html    # <header> + <nav> (navbar)
│   ├── fragments/footer.html    # <footer>
│   ├── index.html
│   └── <resource-plural>/       # one folder per resource: list.html, form.html, detail.html…
└── static/css/app.css           # small project-specific CSS; prefer Tailwind utilities
src/main/java/{basePackage}/controllers/
├── api/   # @RestController  -> JSON, /api/**
└── web/   # @Controller      -> views, /<plural>/**
```

## How the layout works (native Thymeleaf, no layout-dialect dependency)
`layouts/base.html` is a parameterized fragment `layout(title, content)`. Each page replaces its whole
`<html>` with it and passes its own `<title>` and `<section>`:

```html
<html lang="es" xmlns:th="http://www.thymeleaf.org"
      th:replace="~{layouts/base :: layout(~{::title}, ~{::section})}">
<head><title>Productos</title></head>
<body>
<section> … page content … </section>
</body>
</html>
```

The base layout uses semantic HTML: `header` (from `fragments/header`), `main` centered with
`max-w-5xl mx-auto px-4`, and `footer` (from `fragments/footer`), inside `body.min-h-screen flex flex-col`
so the footer stays at the bottom. Add every new section to the `<nav>` list in `fragments/header.html`.

Tailwind is loaded with the v4 browser build (`https://cdn.jsdelivr.net/npm/@tailwindcss/browser@4`), which needs
no Node toolchain. Mention to the user that for production they may want to compile Tailwind with its CLI.

## View controller (verified)
View controllers sit in `controllers/web`, call the **same service** as the REST controller and pass DTOs to the
model. The record DTO works directly as the form object (`th:object` / `th:field`) and with `@Valid` +
`BindingResult`. Use POST-redirect-GET with flash messages.

```java
package {basePackage}.controllers.web;

import {basePackage}.dtos.ProductDto;
import {basePackage}.services.ProductService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/products")
public class ProductViewController {

    private final ProductService productService;

    public ProductViewController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("products", productService.findAll());
        return "products/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("product", new ProductDto(null, "", "", null));
        return "products/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("product", productService.findById(id));
        return "products/form";
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("product") ProductDto product,
                       BindingResult result, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "products/form";
        }
        if (product.id() == null) {
            productService.create(product);
        } else {
            productService.update(product.id(), product);
        }
        redirect.addFlashAttribute("message", "Producto guardado");
        return "redirect:/products";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        productService.delete(id);
        redirect.addFlashAttribute("message", "Producto eliminado");
        return "redirect:/products";
    }
}
```

## List page — `templates/products/list.html`

```html
<!DOCTYPE html>
<html lang="es" xmlns:th="http://www.thymeleaf.org"
      th:replace="~{layouts/base :: layout(~{::title}, ~{::section})}">
<head><title>Productos</title></head>
<body>
<section>
    <div class="flex items-center justify-between mb-6">
        <h1 class="text-2xl font-bold">Productos</h1>
        <a th:href="@{/products/new}" class="rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-700">Nuevo</a>
    </div>
    <p th:if="${message}" th:text="${message}" class="mb-4 rounded-md bg-green-50 p-3 text-green-700"></p>
    <table class="w-full bg-white rounded-lg shadow text-left">
        <thead class="bg-slate-100 text-sm">
        <tr><th class="p-3">Nombre</th><th class="p-3">Precio</th><th class="p-3"></th></tr>
        </thead>
        <tbody>
        <tr th:each="p : ${products}" class="border-t">
            <td class="p-3" th:text="${p.name}">Nombre</td>
            <td class="p-3" th:text="${#numbers.formatDecimal(p.price, 1, 2)}">0.00</td>
            <td class="p-3 text-right space-x-2">
                <a th:href="@{/products/{id}/edit(id=${p.id})}" class="text-indigo-600">Editar</a>
                <form th:action="@{/products/{id}/delete(id=${p.id})}" method="post" class="inline">
                    <button type="submit" class="text-red-600">Eliminar</button>
                </form>
            </td>
        </tr>
        <tr th:if="${#lists.isEmpty(products)}"><td colspan="3" class="p-6 text-center text-slate-500">Sin registros</td></tr>
        </tbody>
    </table>
</section>
</body>
</html>
```

## Form page — `templates/products/form.html`

```html
<!DOCTYPE html>
<html lang="es" xmlns:th="http://www.thymeleaf.org"
      th:replace="~{layouts/base :: layout(~{::title}, ~{::section})}">
<head><title>Producto</title></head>
<body>
<section class="max-w-lg mx-auto">
    <h1 class="text-2xl font-bold mb-6" th:text="${product.id == null} ? 'Nuevo producto' : 'Editar producto'">Producto</h1>
    <form th:action="@{/products}" th:object="${product}" method="post" class="space-y-4 bg-white p-6 rounded-lg shadow">
        <input type="hidden" th:field="*{id}">
        <div>
            <label for="name" class="block text-sm font-medium mb-1">Nombre</label>
            <input th:field="*{name}" class="w-full rounded-md border border-slate-300 px-3 py-2">
            <p th:if="${#fields.hasErrors('name')}" th:errors="*{name}" class="text-sm text-red-600 mt-1"></p>
        </div>
        <div>
            <label for="description" class="block text-sm font-medium mb-1">Descripción</label>
            <textarea th:field="*{description}" class="w-full rounded-md border border-slate-300 px-3 py-2"></textarea>
        </div>
        <div>
            <label for="price" class="block text-sm font-medium mb-1">Precio</label>
            <input th:field="*{price}" type="number" step="0.01" class="w-full rounded-md border border-slate-300 px-3 py-2">
            <p th:if="${#fields.hasErrors('price')}" th:errors="*{price}" class="text-sm text-red-600 mt-1"></p>
        </div>
        <div class="flex justify-end gap-2">
            <a th:href="@{/products}" class="px-4 py-2">Cancelar</a>
            <button type="submit" class="rounded-md bg-indigo-600 px-4 py-2 text-white">Guardar</button>
        </div>
    </form>
</section>
</body>
</html>
```

## Notes
- `spring.thymeleaf.cache=false` and `server.servlet.session.tracking-modes=cookie` are added to
  `application.properties` by the scaffold for UI projects (the latter keeps `;jsessionid` out of redirects).
- HTML forms only send GET/POST, so delete/update actions from views use `POST /<plural>/{id}/delete` etc.,
  while the REST API keeps `PUT`/`DELETE`.
- Keep `GlobalExceptionHandler` scoped to the REST package (`controllers` or `controllers.api`) so view errors
  render error pages instead of JSON.
