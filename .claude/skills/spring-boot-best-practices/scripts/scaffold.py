#!/usr/bin/env python3
"""Scaffold a Spring Boot project following the spring-boot-best-practices conventions.

Creates (never overwrites existing files):
  pom.xml, mvnw, mvnw.cmd, .mvn/wrapper/maven-wrapper.properties, .gitignore, .gitattributes,
  src/main/resources/application.properties, the @SpringBootApplication class, a context test,
  and the layered packages (models, dtos, mappers, repositories, services, controllers).
With --ui it also adds Thymeleaf + Tailwind layout/fragments and a HomeController.

Usage:
  python scaffold.py [--dir PATH] [--artifact-id NAME] [--ui] [--boot-version X.Y.Z]
                     [--description TEXT] [--offline]

Only the Python standard library is used.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import stat
import sys
import urllib.request
from pathlib import Path

GROUP_ID = "com.cesvasza.chat.claude.springboot"
MIN_BOOT = (4, 0, 6)
FALLBACK_BOOT = "4.2.0"
METADATA_URL = (
    "https://repo1.maven.org/maven2/org/springframework/boot/"
    "spring-boot-starter-parent/maven-metadata.xml"
)
LAYER_PACKAGES = {
    "models": "JPA entities (@Entity). Persistence model only; never returned by controllers.",
    "dtos": "Java records used as request AND response bodies. No password / audit fields.",
    "mappers": "Explicit entity <-> DTO converters (toDto / toEntity / updateEntity).",
    "repositories": "Spring Data interfaces extending JpaRepository.",
    "services": "Business logic and transactions; orchestrates repositories and mappers.",
    "controllers": "REST endpoints: validate input, delegate to services, return DTOs.",
}

SKILL_DIR = Path(__file__).resolve().parent.parent
ASSETS = SKILL_DIR / "assets"

THYMELEAF_DEP = """		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-thymeleaf</artifactId>
		</dependency>"""
THYMELEAF_TEST_DEP = """		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-thymeleaf-test</artifactId>
			<scope>test</scope>
		</dependency>"""


def parse_version(v: str):
    m = re.fullmatch(r"(\d+)\.(\d+)\.(\d+)", v.strip())
    return tuple(int(x) for x in m.groups()) if m else None


def latest_boot_version(offline: bool) -> tuple[str, str]:
    """Return (version, source). Picks the newest GA release >= MIN_BOOT."""
    if not offline:
        try:
            with urllib.request.urlopen(METADATA_URL, timeout=10) as resp:
                xml = resp.read().decode("utf-8")
            versions = [parse_version(v) for v in re.findall(r"<version>([^<]+)</version>", xml)]
            ga = sorted(v for v in versions if v and v >= MIN_BOOT)
            if ga:
                return ".".join(map(str, ga[-1])), "maven-central"
        except Exception as exc:  # network errors, proxies, etc.
            print(f"[warn] could not read Maven Central metadata: {exc}", file=sys.stderr)
    return FALLBACK_BOOT, "fallback"


def package_segment(artifact_id: str) -> str:
    seg = re.sub(r"[^a-z0-9]", "", artifact_id.lower())
    if not seg:
        raise SystemExit(f"artifactId '{artifact_id}' has no usable characters for a package name")
    if seg[0].isdigit():
        seg = "app" + seg
    return seg


def class_prefix(artifact_id: str) -> str:
    parts = re.split(r"[^A-Za-z0-9]+", artifact_id)
    name = "".join(p[:1].upper() + p[1:] for p in parts if p)
    if not name or name[0].isdigit():
        name = "App" + name
    return name


def title_from(artifact_id: str) -> str:
    return " ".join(p.capitalize() for p in re.split(r"[^A-Za-z0-9]+", artifact_id) if p)


class Writer:
    def __init__(self, root: Path):
        self.root = root
        self.created: list[str] = []
        self.skipped: list[str] = []

    @staticmethod
    def _long(path: Path) -> Path:
        # Deep Java packages easily exceed Windows' 260-char MAX_PATH; the \\?\ prefix lifts that limit.
        if os.name == "nt" and not str(path).startswith("\\\\?\\"):
            return Path("\\\\?\\" + str(path.resolve()))
        return path

    def write(self, rel: str, content: str | bytes, executable: bool = False):
        path = self._long(self.root / rel)
        if path.exists():
            self.skipped.append(rel)
            return
        path.parent.mkdir(parents=True, exist_ok=True)
        if isinstance(content, bytes):
            path.write_bytes(content)
        else:
            # newline="" keeps the template's line endings (mvnw must stay LF)
            with open(path, "w", encoding="utf-8", newline="") as fh:
                fh.write(content)
        if executable:
            path.chmod(path.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
        self.created.append(rel)


def render(template: str, values: dict[str, str]) -> str:
    for key, val in values.items():
        template = template.replace("{{" + key + "}}", val)
    return template


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--dir", default=".", help="project root (default: current directory)")
    ap.add_argument("--artifact-id", help="defaults to the project directory name")
    ap.add_argument("--ui", action="store_true", help="add Thymeleaf + Tailwind web UI (monolith)")
    ap.add_argument("--boot-version", help="force a Spring Boot version (must be >= 4.0.6)")
    ap.add_argument("--description", default="Spring Boot application")
    ap.add_argument("--offline", action="store_true", help="skip the Maven Central version lookup")
    args = ap.parse_args()

    root = Path(args.dir).resolve()
    root.mkdir(parents=True, exist_ok=True)
    artifact_id = (args.artifact_id or root.name).strip().lower().replace(" ", "-")
    seg = package_segment(artifact_id)
    base_package = f"{GROUP_ID}.{seg}.app"
    pkg_path = "src/main/java/" + base_package.replace(".", "/")
    test_path = "src/test/java/" + base_package.replace(".", "/")
    app_class = class_prefix(artifact_id) + "Application"

    if args.boot_version:
        v = parse_version(args.boot_version)
        if not v or v < MIN_BOOT:
            raise SystemExit("--boot-version must be a GA version >= 4.0.6")
        boot_version, boot_source = args.boot_version, "argument"
    else:
        boot_version, boot_source = latest_boot_version(args.offline)

    values = {
        "artifactId": artifact_id,
        "bootVersion": boot_version,
        "description": args.description,
        "basePackage": base_package,
        "dbName": seg,
        "appTitle": title_from(artifact_id),
    }
    w = Writer(root)

    # --- build files ---
    pom = render((ASSETS / "pom.xml.template").read_text(encoding="utf-8"), values)
    pom = pom.replace("<!--{{thymeleafDependency}}-->\n", THYMELEAF_DEP + "\n" if args.ui else "")
    pom = pom.replace("<!--{{thymeleafTestDependency}}-->\n", THYMELEAF_TEST_DEP + "\n" if args.ui else "")
    w.write("pom.xml", pom)

    wrapper = ASSETS / "maven-wrapper"
    w.write("mvnw", (wrapper / "mvnw").read_bytes(), executable=True)
    w.write("mvnw.cmd", (wrapper / "mvnw.cmd").read_bytes())
    w.write(".mvn/wrapper/maven-wrapper.properties",
            (wrapper / ".mvn/wrapper/maven-wrapper.properties").read_bytes())
    w.write(".gitignore", (ASSETS / "gitignore.template").read_bytes())
    w.write(".gitattributes", (ASSETS / "gitattributes.template").read_bytes())

    props = render((ASSETS / "application.properties.template").read_text(encoding="utf-8"), values)
    if args.ui:
        props += "\n# --- Thymeleaf (disable cache in dev; DevTools also does this) ---\nspring.thymeleaf.cache=false\n# keep the session id out of redirect URLs\nserver.servlet.session.tracking-modes=cookie\n"
    w.write("src/main/resources/application.properties", props)

    # --- java sources ---
    w.write(f"{pkg_path}/{app_class}.java", f"""package {base_package};

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class {app_class} {{

    public static void main(String[] args) {{
        SpringApplication.run({app_class}.class, args);
    }}

}}
""")
    w.write(f"{test_path}/{app_class}Tests.java", f"""package {base_package};

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class {app_class}Tests {{

    @Test
    void contextLoads() {{
    }}

}}
""")

    # package-info.java keeps each layer package in git even before it has classes
    for pkg, doc in LAYER_PACKAGES.items():
        w.write(f"{pkg_path}/{pkg}/package-info.java", f"/**\n * {doc}\n */\npackage {base_package}.{pkg};\n")

    if args.ui:
        ui = ASSETS / "thymeleaf"
        for rel in ("layouts/base.html", "fragments/header.html", "fragments/footer.html", "index.html"):
            w.write(f"src/main/resources/templates/{rel}",
                    render((ui / rel).read_text(encoding="utf-8"), values))
        w.write("src/main/resources/static/css/app.css", (ui / "static/css/app.css").read_bytes())
        w.write(f"{pkg_path}/controllers/web/HomeController.java", f"""package {base_package}.controllers.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {{

    @GetMapping("/")
    public String home() {{
        return "index";
    }}

}}
""")

    print(json.dumps({
        "root": str(root),
        "groupId": GROUP_ID,
        "artifactId": artifact_id,
        "basePackage": base_package,
        "applicationClass": f"{base_package}.{app_class}",
        "springBootVersion": boot_version,
        "springBootVersionSource": boot_source,
        "ui": args.ui,
        "created": w.created,
        "skippedExisting": w.skipped,
        "run": "./mvnw -DskipTests spring-boot:run   (Windows: .\\mvnw.cmd -DskipTests spring-boot:run)",
    }, indent=2))


if __name__ == "__main__":
    main()
