# SIGEC — POC de gestion de change

Projet précontractuel de démonstration sur données exclusivement fictives. Aucun système institutionnel réel n'est connecté.

## Repères

- Spécifications : [`docs/kit/00_Guide.md`](docs/kit/00_Guide.md)
- Décisions : [`docs/adr`](docs/adr)
- Avancement : [`docs/progress/STATUS.md`](docs/progress/STATUS.md)
- Compose local : [`sigec-infrastructure/README.md`](sigec-infrastructure/README.md)
- Règles de développement : [`AGENTS.md`](AGENTS.md)

## Socle retenu

Java 21, Spring Boot 4.2.0, Spring Modulith 2.2.0, Angular 22.3.2, TypeScript 6.0.3, Node 24.24.0, PostgreSQL 18.7 et Keycloak 26.8.4. Les versions et leurs limites sont détaillées dans ADR-0001. Le backend est un seul artefact Maven, organisé en modules par package `com.sigec`. Les migrations Flyway exécutables appartiendront exclusivement à `sigec-backend/src/main/resources/db/migration`.

## Vérification du socle

Avec JDK 21 et Node.js 24.24.0 :

```text
./mvnw verify
cd sigec-frontend
npm ci
npm run build
```

Le Maven Wrapper (Maven 3.9.12 et SHA-256 de la distribution) et `package-lock.json` sont présents. Sous Windows, utiliser `mvnw.cmd verify` à la place de `./mvnw verify`. Le journal d'avancement indique les résultats réellement observés et les vérifications restant à faire.
