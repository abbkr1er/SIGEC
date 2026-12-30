# SIG-004 — Portes CI

Le workflow [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml) s'exécute sur les pull requests vers `main`, les pushes sur `main` et à la demande. Ses quatre jobs indépendants sont `backend`, `frontend`, `secrets` et `dependencies`. Aucun job ne dispose de secrets de déploiement. Un code de sortie non nul bloque le job.

- `backend` : `./mvnw -B --no-transfer-progress verify` avec Java 21, ce qui exécute les tests JUnit et la vérification Modulith présents.
- `frontend` : `npm ci`, build Angular et `npm audit --audit-level=high` avec Node 24.24.0. Le socle ne contient pas encore de tests frontend ni de lint ; ajouter ces commandes quand leurs tickets les livreront.
- `secrets` : Trivy sur les fichiers du dépôt ; toute détection est bloquante. Le job exécute d'abord Maven pour remplir son cache de POM, dont Trivy a besoin lors de l'analyse du dépôt. Ne jamais joindre un rapport contenant des valeurs de secrets à un artefact public.
- `dependencies` : Trivy sur les manifestes Maven et le lockfile npm ; les vulnérabilités HIGH et CRITICAL sont bloquantes. Le job remplit aussi son propre cache Maven. Le scan dépend des bases de vulnérabilités disponibles au moment de l'exécution ; une erreur de téléchargement échoue le job.

Pour rendre les échecs **bloquants pour les fusions**, configurer la protection de `main` dans l'hébergeur Git après le premier run du workflow : imposer une pull request, une revue indépendante et les quatre checks `backend`, `frontend`, `secrets` et `dependencies` ; interdire le contournement des règles. Vérifier avec une PR de test qu'un check rouge empêche réellement la fusion. La présence du YAML seule n'active pas cette protection.

Les tests PostgreSQL/Keycloak, E2E, SAST, SBOM et scans d'images prévus par les documents 10 et 12 seront ajoutés lorsque les services, tests et images correspondants seront livrés. Ne pas les déclarer exécutés dans SIG-004.
