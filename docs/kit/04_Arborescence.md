# SIGEC — Arborescence détaillée du projet

Version 1.0 | 26 décembre 2026 | Projet pour validation

## 01 — Objet et conventions

Références : document 01 V1.1, document 02 V1.0, document 03 V1.0. Le présent document fixe les chemins canoniques du futur dépôt. Les noms sigec-backend et sigec-frontend remplacent les noms courts du brouillon V0.1. Le package Java com.sigec est provisoire, à confirmer avant publication. Un seul artefact backend Maven, un seul déploiement Spring Boot ; les modules métier sont des packages Spring Modulith, non des microservices ni des sous-projets Maven indépendants.

ARB-001 : aucun fichier réel, secret ou donnée institutionnelle dans Git. Les répertoires présentés sont des cibles de création, non du code déjà livré. Les versions des outils seront fixées par ADR après qualification. Les documents 05 à 16 restent à aligner sur ces chemins.

## 02 — Racine du monorepo

```text
sigec/
  AGENTS.md
  README.md
  pom.xml
  mvnw / mvnw.cmd
  .mvn/wrapper/
  .gitignore
  .editorconfig
  .env.example
  compose.yaml
  sigec-backend/
  sigec-frontend/
  sigec-simulators/
  sigec-database/
  sigec-infrastructure/
  sigec-tests/
  scripts/
  docs/
  .github/workflows/
```
Le pom racine agrège uniquement sigec-backend au démarrage. Les simulateurs et Angular ont leur propre cycle de build. README décrit les prérequis, commandes et limites POC ; AGENTS fixe les règles impératives. compose.yaml est le point d'entrée unique de l'environnement local. Les fichiers .env réels, target/, node_modules/, dist/, rapports de tests et volumes sont exclus de Git.

## 03 — Backend et modules Spring Modulith

```text
sigec-backend/
  pom.xml
  Dockerfile
  src/main/java/com/sigec/
    SigecApplication.java
    bootstrap/
    shared/
    referential/
    institution/
    access/
    regulatory/
    domiciliation/
    transfer/
    repatriation/
    retrocession/
    allocation/
    compliance/
    workflow/
    document/
    reconciliation/
    reporting/
    integration/
    audit/
    notification/
  src/main/resources/
    application.yml
    application-local.yml
    application-poc.yml
    db/migration/
  src/test/java/com/sigec/
  src/test/resources/
```
SigecApplication est à la racine pour la détection des modules. bootstrap contient la configuration d'assemblage, shared uniquement des types stables (identifiants, Money, enveloppes). Aucun service métier générique dans shared. Chaque module est déclaré dans package-info.java ; les API publiques sont des interfaces et DTO à la racine du module ou dans un package api annoté @NamedInterface. Les dépendances autorisées sont déclarées explicitement.

## 04 — Patron hexagonal obligatoire

```text
com/sigec/retrocession/
  package-info.java
  api/
    package-info.java
    RetrocessionOperations.java
    RetrocessionRequest.java
    RetrocessionResult.java
  domain/
    model/Retrocession.java
    model/RetrocessionId.java
    service/RetrocessionCalculator.java
    event/RetrocessionApproved.java
  application/
    usecase/ApproveRetrocession.java
    port/out/RetrocessionRepository.java
  adapters/
    in/web/RetrocessionController.java
    out/persistence/RetrocessionJpaEntity.java
    out/persistence/RetrocessionJpaRepository.java
    out/persistence/RetrocessionRepositoryAdapter.java
```
Le domaine reste Java pur, sans JPA ni Spring MVC. Les adaptateurs dépendent des ports, jamais l'inverse. Le service d'application porte la transaction et orchestre accès, réglementation, audit et notification si requis. Les DTO HTTP ne sont pas les entités JPA. Aucun module ne lit les repositories d'un autre. Les événements publics sont exposés via api, les événements internes restent dans domain.

## 05 — Catalogue et propriété des modules

com.sigec.referential — Pays, devises, calendriers et catégories. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.institution — Établissements et rattachements. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.access — Identités stables, mandats et périmètres. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.regulatory — Règles, versions, décisions et évaluations. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.domiciliation — Dossiers import/export. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.transfer — Demandes et exécutions simulées. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.repatriation — Recettes et affectations. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.retrocession — Obligations et rétrocessions. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.allocation — Demandes, quotas et décisions. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.compliance — Alertes et anomalies. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.workflow — Tâches et transitions génériques. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.document — Métadonnées et stockage privé. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.reconciliation — Lots, correspondances et écarts. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.reporting — Projections et exports. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.integration — Contrats externes et inbox. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.audit — Journal append-only. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

com.sigec.notification — Outbox, modèles et tentatives. Propriétaire des écritures de son domaine ; accès externe via API publique ou événement contractuel.

## 06 — Moteur réglementaire et Maker-Checker

```text
regulatory/
  api/RuleEvaluationService.java
  api/RuleEvaluationContext.java
  api/RuleEvaluationResult.java
  domain/model/RuleDefinition.java
  domain/model/RuleVersion.java
  domain/model/RuleExecution.java
  domain/model/RuleApproval.java
  domain/service/RuleResolver.java
  domain/service/TypedExpressionEvaluator.java
  domain/service/RuleConflictDetector.java
  application/usecase/CreateRuleDraft.java
  application/usecase/SimulateRule.java
  application/usecase/SubmitRule.java
  application/usecase/ApproveRule.java
  application/usecase/RejectRule.java
  application/usecase/ActivateRule.java
  application/usecase/WithdrawRule.java
  application/port/out/RuleVersionRepository.java
  adapters/in/web/RegulatoryController.java
  adapters/in/scheduling/RuleActivationJob.java
  adapters/out/persistence/
```
DSL JSON typée : schéma, opérateurs autorisés et limites de complexité ; aucune exécution arbitraire. Les valeurs réglementaires, dates, périmètres, conditions et formules sont administrables et versionnées. Les versions publiées sont immuables. Toute modification, retrait, suspension ou réactivation exige un maker et un checker distincts (identité stable de personne), vérifiés côté serveur. La simulation ne publie rien. L'activation programmée ne peut activer qu'une version approuvée. Les règles de sécurité ne sont pas désactivables par paramétrage. Une nouvelle primitive non prise en charge peut nécessiter une évolution logicielle.

## 07 — Audit et notifications

```text
audit/
  api/AuditRecorder.java
  api/AuditEvent.java
  domain/model/AuditEntry.java
  application/usecase/RecordAudit.java
  application/port/out/AuditStore.java
  adapters/out/persistence/
  adapters/in/web/AuditQueryController.java
notification/
  api/NotificationEnqueuer.java
  domain/model/NotificationEvent.java
  domain/model/DeliveryAttempt.java
  application/usecase/DispatchPendingEmails.java
  application/port/out/MailSender.java
  adapters/out/smtp/SmtpMailAdapter.java
  adapters/out/persistence/
  adapters/in/scheduling/OutboxWorker.java
```
Toute mutation doit persister auteur, action, objet, horodatage, motif lorsque requis, corrélation et valeurs avant/après filtrées dans la même transaction. Échec audit = rollback. Les refus et connexions échouées sont journalisés hors transaction annulée. Les changements Keycloak, infrastructure et migrations nécessitent leurs propres journaux protégés et corrélables. Aucun mot de passe, jeton ou secret dans les traces. Le compte applicatif ne peut modifier ni supprimer le journal. Les notifications réglementaires obligatoires sont inscrites dans l'outbox dans la transaction ; SMTP intervient après commit, avec reprise, suivi des tentatives et alertes. L'envoi est au moins une fois, doublons possibles ; utiliser un identifiant stable de message. SMTP de test uniquement.

## 08 — Frontend Angular

```text
sigec-frontend/
  package.json / package-lock.json
  angular.json / tsconfig.json
  Dockerfile
  src/
    main.ts
    app/
      app.config.ts / app.routes.ts
      core/auth/ / core/http/ / core/config/
      core/i18n/ / core/errors/
      shared/components/ / shared/models/
      layouts/institutional-shell/
      features/
        dashboard/ / institutions/ / users/
        domiciliation/ / transfers/
        repatriation/ / retrocession/ / allocation/
        compliance/ / reconciliation/ / reporting/
        documents/ / regulatory/ / audit/
        notifications/
    assets/i18n/fr.json
    assets/i18n/en.json
    styles.scss
```
Chaque feature contient routes, pages, components, data-access et models selon besoin. Regulatory contient pages catalogue, éditeur, simulation, file de validation, historique et comparaison des versions. Audit propose recherche et consultation en lecture seule. Guards et menus ne remplacent jamais les contrôles serveur. Jetons en mémoire, OIDC PKCE, aucun secret frontend. Les montants API sont des chaînes décimales ; aucun calcul financier faisant autorité en JavaScript.

## 09 — Persistance et migrations

```text
sigec-backend/src/main/resources/db/migration/
  V001__create_referential_and_institution.sql
  V002__create_access.sql
  V003__create_audit.sql
  V004__create_notification_outbox.sql
  V005__create_regulatory.sql
  V006__create_workflow.sql
  V007__create_domiciliation.sql
  ...
sigec-database/
  seed-data/poc/
  scripts/verify-schema.sql
  README.md
```
Les numéros sont proposés et seront attribués dans l'ordre réel de livraison. Une migration appliquée est immuable ; toute correction est une nouvelle migration. Les seeds fictifs sont chargés via un profil explicite et non dans les migrations structurelles. Un seul emplacement Flyway. Les schémas et tables appartiennent aux modules ; clés étrangères intermodules documentées. Compte de migration distinct, Hibernate validate, UUID, NUMERIC et BigDecimal. Le reset POC doit être autorisé, audité et exclure les journaux protégés.

## 10 — Simulateurs et contrats

```text
sigec-simulators/
  README.md
  bank-cbs/
  central-bank/
  customs/
  settlement/
  fixtures/
  contracts/
docs/api/
  openapi/sigec-v1.yaml
  examples/
  external-contracts/
```
Chaque simulateur possède son Dockerfile, ses fixtures synthétiques et ses tests de contrat. Les ports externes sont définis dans les modules consommateurs ; integration expose les adaptateurs anticorruption via contrats publics. Les simulateurs couvrent succès, erreur, timeout, doublon et réponse tardive. Aucun endpoint réel BEAC. OpenAPI versionné ; les contrats externes POC sont explicitement fictifs. Les appels réseau ne sont pas effectués dans une transaction financière.

## 11 — Infrastructure et scripts

```text
sigec-infrastructure/
  nginx/conf.d/sigec.conf
  keycloak/realm-poc.json
  compose/compose.poc.yaml
  monitoring/
  backup/
  README.md
scripts/
  bootstrap-local.sh
  smoke-test.sh
  backup.sh
  restore.sh
  reset-poc.sh
  deploy-poc.sh
```
Le fichier compose racine orchestre PostgreSQL, Keycloak, backend, frontend/Nginx, SMTP de test et simulateurs. Le fichier overlay POC ajoute les contraintes de déploiement ; pas de duplication des services. Seul HTTPS est exposé au public ; SSH restreint, base et SMTP privés. Secrets injectés hors Git. Les scripts sont idempotents lorsque possible, échouent explicitement, journalisent les actions et exigent confirmation pour opérations destructives. Les répertoires Kubernetes et haute disponibilité ne sont pas créés avant ADR justifié.

## 12 — Tests et CI/CD

```text
sigec-backend/src/test/java/com/sigec/
  architecture/ModularityTest.java
  architecture/HexagonalArchitectureTest.java
  regulatory/ / audit/ / notification/
  domiciliation/ / retrocession/ ...
sigec-tests/
  e2e/ (Playwright)
  contracts/
  performance/
  security/
  fixtures/
.github/workflows/
  ci.yml
  security.yml
  deploy-poc.yml
```
Tests unitaires et intégration proches des modules ; Testcontainers PostgreSQL et tests IAM. CI : Maven verify, npm ci, lint, build, tests, contrôle des frontières Spring Modulith et ArchUnit, scan secrets/dépendances/images et SBOM. Déploiement POC sur approbation manuelle après CI verte. Tests bloquants : auto-approbation refusée, concurrence de décisions, audit atomique, outbox atomique, reprise SMTP, isolation institutionnelle, changement de règle sans redéploiement et reproduction historique. Aucun résultat de test n'est revendiqué à ce stade.

## 13 — Documentation et conventions

```text
docs/
  kit/ (documents 00 à 16)
  adr/ADR-001-monolithe-modulaire.md
  architecture/diagrams/
  api/
  security/
  operations/
  tests/traceability.md
  changelog.md
```
Java : packages minuscules, classes PascalCase, méthodes camelCase. Angular : fichiers kebab-case, classes PascalCase. SQL : snake_case. API : /api/v1, ressources cohérentes, identifiants de corrélation. Les noms techniques sont en anglais, la documentation et les libellés métier en français avec traduction anglaise. Une seule source canonique par contrat ou migration. Les changements de structure nécessitent un ADR et une mise à jour de la documentation.

## 14 — Ordre d’initialisation et critères de recette

Étape 1 : dépôt privé, AGENTS, README, Maven Wrapper, lockfiles, ADR des versions. Étape 2 : backend minimal, frontend, Compose, PostgreSQL et Keycloak. Étape 3 : tests de frontières, accès institutionnel, audit et outbox. Étape 4 : moteur réglementaire, Maker-Checker, simulation et emails. Étape 5 : modules métier par tranches verticales. Étape 6 : simulateurs, reporting, tests E2E et déploiement.

ARB-AC-01 : clone vierge compilable via ./mvnw verify et npm ci puis build dans sigec-frontend. ARB-AC-02 : docker compose config valide, démarrage documenté. ARB-AC-03 : aucun cycle de modules ni accès aux repositories étrangers. ARB-AC-04 : aucun secret ni donnée réelle. ARB-AC-05 : tests réglementaires, audit et notifications réussis avant démonstration. ARB-AC-06 : migrations et contrats sans duplication. Ces critères sont des objectifs de recette, pas des résultats déjà obtenus.

Questions ouvertes : namespace définitif, versions exactes, hébergement institutionnel, politiques de conservation et normes BEAC. Le document 05 détaillera le modèle conceptuel des données.
