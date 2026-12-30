# État de développement SIGEC

- Date : 2026-12-30
- Branche : `feat/SIG-003-monorepo` dans `SIGEC/sigec`
- Ticket / statut : SIG-003 / DONE (socle créé, builds locaux réussis, commit local autorisé)
- Dépendances validées : ADR-0001 et ADR-0002 acceptées ; corrections Angular 22.3.2 et TypeScript 6.0.3 acceptées le 2026-12-30
- Fichiers modifiés : kit dans `docs/kit`, ADR et progression dans `docs/`, `AGENTS.md`, README, `.gitignore`, `.editorconfig`, `.env.example`, Maven Wrapper, POM racine et backend, application et test Modulith, frontend Angular et lockfile, six répertoires canoniques avec sous-structures
- ADR / décisions : Spring Boot 4.2.0, Spring Modulith 2.2.0, Java 21, Angular Core/CLI/Build/Material 22.3.2, Node 24.24.0, TypeScript 6.0.3, PostgreSQL 18.7, Keycloak 26.8.4 ; montants `NUMERIC(24,8)`, taux `NUMERIC(30,12)`
- Commandes et résultats : archives officielles JDK 21, Node 24 et Maven 3.9.12 téléchargées et empreintes vérifiées ; `mvnw.cmd -B verify` : BUILD SUCCESS, 1 test Modulith, 0 échec ; `npm ci` : succès, 252 paquets, 0 vulnérabilité signalée ; `npm run build` : code 0 et bundle généré ; 14 dépendances frontend directes vérifiées dans `package-lock.json` ; `git diff --check` : code 0 ; PDF du kit marqués binaires, caches et builds ignorés par Git ; `mvnw` marqué exécutable
- Tests non exécutés : PostgreSQL et DB-02, Keycloak, tests métiers, E2E et scans transverses ; non couverts par le socle SIG-003
- Risques / blocages : Docker Desktop sans daemon actif ; npm avertit que quatre scripts d'installation optionnels ne sont pas approuvés, mais le build Angular réussit ; `docs/kit` contient des PDF de référence et aucune archive ZIP ; aucun service institutionnel réel connecté
- Prochaine action : poursuivre par SIG-004 (CI) et SIG-005 (Compose local) selon dépendances
- Validation humaine : ADR-0001 et ADR-0002 acceptées ; commit local SIG-003 autorisé le 2026-12-30
