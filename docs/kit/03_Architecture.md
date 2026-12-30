# SIGEC — Architecture logicielle détaillée

Version 1.0 | 26 décembre 2026 | Projet pour validation

Références : Document 01 V1.1 ; Document 02 V1.0.

## Sommaire

1. Objet et décisions structurantes
2. Contexte et frontières de confiance
3. Vue conteneurs et communications
4. Cartographie des modules et propriété des données
5. Architecture hexagonale et dépendances
6. Moteur réglementaire transversal
7. Gouvernance Maker-Checker
8. Audit transversal et intégrité
9. Notifications et outbox transactionnelle
10. Séquences métier et cohérence financière
11. Modèle de persistance et concurrence
12. API et intégrations
13. Frontend et sécurité
14. Déploiement et exploitation du POC
15. Évolution vers la production
16. ADR, traçabilité et critères de recette

## 1. Objet et décisions structurantes

ARC-001 — Ce document décline le document 01 V1.1 et le document 02 V1.0. Il décrit une architecture proposée, non homologuée. Le POC utilise exclusivement des données fictives et ne déclenche aucun paiement réel.

Le monolithe modulaire est une unité de déploiement, non un ensemble de microservices. Chaque domaine possède ses données et son API interne. Les frontières doivent être vérifiées automatiquement. Le frontend est livré séparément. Java 21, Spring Boot, Spring Modulith, Angular, PostgreSQL, Flyway et Keycloak constituent le socle.

Décisions : DSL réglementaire JSON typée pour le POC conformément à TEC-052 ; pas de Kafka, Kubernetes ou Redis obligatoire. Les versions exactes seront qualifiées par ADR. Les besoins BEAC de production restent à confirmer.

## 2. Contexte et frontières de confiance

Acteurs : agents et valideurs des banques, directions nationales, superviseurs régionaux, décideurs, auditeurs, administrateurs réglementaires et techniques. Les banques sont isolées par institution ; les directions nationales par pays ; les superviseurs par mandat. Aucun rôle technique ne confère implicitement un droit métier.

Les systèmes externes sont représentés par des simulateurs CBS, banque centrale, douanes et règlement. Ils ne sont pas des interfaces officielles. L'adaptateur anticorruption transforme les messages externes en commandes internes validées. Les données externes ne sont jamais considérées fiables par défaut.

Le navigateur est non fiable. Le backend valide identité, périmètre, état, contenu et concurrence. Les services internes et la base ne sont pas exposés sur Internet.

## 3. Vue conteneurs et communications

Nginx termine TLS et distribue les ressources Angular, /api et les routes OIDC nécessaires. Angular utilise Authorization Code + PKCE ; les jetons sont conservés en mémoire selon TEC-040. Spring Security vérifie issuer, audience, signature et expiration. Keycloak possède une base logique et des identifiants distincts.

Spring Boot héberge les modules et les workers planifiés. PostgreSQL héberge les données métier, l'audit et l'outbox. Un stockage de documents derrière un port abstrait est utilisé ; le POC peut utiliser un volume privé. SMTP de test capture les courriels, sans envoi aux institutions réelles.

Les flux HTTP externes ont des délais limites, des identifiants de corrélation et des politiques de reprise. Les appels réseau ne se déroulent pas dans les transactions financières.

```mermaid
flowchart TD
  U[Portails Angular] --> N[Nginx HTTPS]
  N --> B[Backend Spring Modulith]
  U --> K[Keycloak OIDC]
  B --> K
  B --> P[(PostgreSQL)]
  B --> D[Stockage privé]
  B --> S[Simulateurs]
  B --> M[SMTP test]
```

## 4. Cartographie des modules et propriété des données

referential : pays, devises, calendriers, catégories et taux de référence. institution : établissements et rattachements. access : affectations, identité stable de personne et périmètres. regulatory : définitions, versions, paramètres, décisions et exécutions de règles.

domiciliation : dossiers import/export. transfer : demandes et exécutions simulées. repatriation : recettes et affectations. retrocession : obligations et rétrocessions simulées. allocation : demandes, quotas et décisions. compliance : anomalies et alertes. workflow : transitions et tâches génériques, sans devenir propriétaire des agrégats métier.

document : métadonnées, versions et accès aux fichiers. reconciliation : lots, correspondances et écarts. reporting : projections et exports. integration : contrats externes et inbox. audit : journal append-only. notification : outbox, modèles, destinataires et tentatives. bootstrap : assemblage et configuration.

Chaque module expose des DTO et commandes stables ; aucune entité JPA ou repository n'est partagé. Les clés étrangères entre modules sont limitées aux références stables et documentées. Les projections ne permettent aucune mutation métier.

## 5. Architecture hexagonale et dépendances

Chaque module comporte domain (agrégats, objets valeur, invariants), application (cas d'utilisation, ports), adapters.in (REST, événements entrants), adapters.out (JPA, SMTP, stockage). Le domaine ne dépend ni de Spring MVC ni de JPA. Les transactions sont définies dans les services d'application.

Les modules métier appellent les API publiques de referential, institution, access, regulatory, workflow, audit et notification selon besoin. regulatory ne dépend pas des modules consommateurs ; il reçoit un contexte typé. reporting et reconciliation consomment des événements ou des API publiques, jamais des repositories étrangers. integration traduit les entrées vers les API métier ; les adaptateurs sortants sont invoqués par workers.

Les dépendances doivent former un graphe acyclique. Spring Modulith ApplicationModules.verify() et des tests ArchUnit vérifient les packages internes, les dépendances et l'absence d'accès direct aux repositories étrangers. Les contrats partagés sont limités à identifiants, types monétaires et enveloppes d'événement.

```mermaid
flowchart TD
  REST[Adaptateur REST] --> APP[Cas utilisation]
  APP --> DOM[Domaine]
  APP --> PORT[Ports sortants]
  JPA[Adaptateur JPA] -. implemente .-> PORT
  JPA --> DB[(PostgreSQL)]
```

## 6. Moteur réglementaire transversal

ARC-REG-01 — Toute disposition réglementaire prise en charge est configurable par les administrateurs habilités : taux, seuils, délais, formules, conditions, exemptions, calendriers, documents, circuits et priorités. Aucun chiffre réglementaire dans les constantes Java, TypeScript ou migrations structurelles ; les exemples sont des seeds fictifs versionnés.

RuleDefinition identifie la règle ; RuleVersion contient scope, conditions, paramètres typés, formule, référence juridique, priorité, période de validité, empreinte et état. RuleExecution conserve les versions exactes, entrées minimales, résultat, arrondi et version du moteur. Les versions actives sont immuables.

La DSL JSON autorise comparaisons, opérations décimales bornées, dates, ensembles et tables de décision. Validation de types, unités, profondeur, coût et division par zéro ; aucune exécution arbitraire Java/SQL, aucun accès réseau. Une nouvelle primitive métier peut nécessiter du code. Les invariants de sécurité ne sont pas configurables.

Résolution : contexte métier et date de référence explicite ; sélectionner les versions approuvées applicables, appliquer priorité et spécificité configurées ; bloquer si absence ou ambiguïté. Calculer en BigDecimal, appliquer arrondi versionné. Persister le résultat et sa provenance avec l'opération. Une correction rétroactive crée une décision corrective liée, sans réécrire l'historique.

## 7. Gouvernance Maker-Checker

ARC-REG-02 — Création, modification, suspension, retrait et réactivation passent par une demande versionnée. BROUILLON → SOUMIS → APPROUVE_PROGRAMME → ACTIF ; REJETE, RETIRE et EXPIRE sont des états contrôlés. Les transitions de retrait ou suspension sont portées par une demande distincte, sans édition du contenu actif.

Le Maker simule l'impact, soumet le contenu et son empreinte. Le Checker doit être une personne distincte, habilitée au périmètre. Comparer un identifiant stable de personne, non un rôle ou login. La modification d'un contenu soumis invalide la soumission. L'approbation vérifie version, empreinte, état, conflits temporels et habilitations dans une transaction verrouillée.

Le scheduler active uniquement les décisions approuvées à la date d'effet. Si retard ou incohérence, bloquer l'évaluation concernée et alerter plutôt que choisir silencieusement une règle. Les interventions DBA exceptionnelles sont contrôlées et auditées hors application. Aucun super-admin ne peut contourner le workflow applicatif.

```mermaid
sequenceDiagram
  participant M as Maker
  participant A as API
  participant C as Checker
  participant P as PostgreSQL
  participant W as Worker
  M->>A: Soumettre version + simulation
  A->>P: Version + audit + outbox (commit)
  W->>P: Lire outbox
  W-->>C: Email de soumission
  C->>A: Approuver empreinte
  A->>A: Identite distincte et droits
  A->>P: Decision + audit + outbox (commit)
  W-->>M: Email de decision
```

## 8. Audit transversal et intégrité

ARC-AUD-01 — Toute mutation métier ou administrative réussie produit un événement audit dans la même transaction PostgreSQL. En cas d'échec de l'audit, rollback. Couvrir API, traitements batch, changements d'habilitations, paramètres, documents, imports, corrections, réinitialisations et actions automatiques. Les accès sensibles, exports, connexions et refus sont journalisés séparément pour survivre à un rollback métier.

AuditEvent : UUID, horodatage UTC, acteur/personne ou service, rôle, institution, action, objet, identifiant, ancienne/nouvelle valeur filtrée, motif, résultat, corrélation, version et origine. Ne jamais journaliser secrets, jetons, mots de passe ou contenu documentaire sensible. Les valeurs sensibles sont masquées ou représentées par empreinte selon politique.

Compte applicatif autorisé à insérer mais non modifier/supprimer le journal ; lecture réservée et elle-même auditée. Chaînage d'empreintes et export signé vers stockage séparé sont des renforcements proposés ; une DB seule ne garantit pas l'immutabilité contre un DBA. Collecter également les événements Keycloak, Nginx et exploitation via un canal distinct. Réconciliation périodique des traces externes et alertes en cas de rupture.

## 9. Notifications et outbox transactionnelle

ARC-NOT-01 — Les changements réglementaires déclenchent des emails obligatoires : soumission, rejet, approbation, programmation, activation, retrait et incident. Les destinataires et modèles sont configurables, mais les événements obligatoires ne peuvent être désactivés. Les changements de destinataires obligatoires suivent un contrôle renforcé.

L'événement outbox est inséré dans la même transaction que la décision et l'audit. Un worker revendique les lignes avec verrou ou bail, envoie après commit et conserve statut, nombre de tentatives, prochaine échéance, erreur filtrée et identifiant de message. Reprise exponentielle bornée, état DEAD et reprise manuelle auditée. Alerte d'échec par canal indépendant si SMTP indisponible.

SMTP ne garantit pas exactement une livraison : un crash après acceptation peut provoquer un doublon. Utiliser une clé d'événement stable, dédupliquer localement et rendre les messages tolérants aux doublons. Un email n'est jamais une autorisation d'approbation ; renvoyer vers l'interface authentifiée. Le POC utilise uniquement une boîte de capture SMTP.

```mermaid
sequenceDiagram
  participant A as Application
  participant P as PostgreSQL
  participant W as Worker
  participant S as SMTP test
  A->>P: Mutation + audit + outbox
  P-->>A: Commit ou rollback
  W->>P: Revendiquer evenement
  W->>S: Envoyer email
  S-->>W: Acceptation ou erreur
  W->>P: Statut et prochaine tentative
```

## 10. Séquences métier et cohérence financière

Domiciliation : agent banque crée dossier, moteur vérifie seuils et pièces, agent soumet, valideur banque transmet, direction nationale instruit, valideur décide. Chaque transition vérifie état et version, écrit audit et événements. Les pièces restent sous contrôle du module document.

Rapatriement : réception simulée via integration, déduplication par source et référence, affectation partielle à la domiciliation, contrôle du solde et de la devise, évaluation réglementaire, création d'une obligation de rétrocession. La décision de rétrocession verrouille l'obligation et empêche un cumul supérieur à la base autorisée. Rapprochement des confirmations simulées ; aucune écriture comptable officielle.

Allocation : demande, instruction, contrôle du quota paramétré, décision distincte, réservation atomique du quota. Les états de décision et de règlement sont séparés. Une annulation crée une transition compensatrice auditée ; jamais de suppression d'un historique financier.

Les événements internes critiques sont écrits avec l'état métier. Les projections reporting sont éventuellement cohérentes et affichent leur date de fraîcheur. Les décisions financières lisent les données autoritatives, jamais une projection ou un cache.

```mermaid
sequenceDiagram
  participant I as Integration
  participant R as Rapatriement
  participant E as Moteur reglementaire
  participant T as Retrocession
  I->>R: Recette simulee idempotente
  R->>E: Evaluer contexte et date
  E-->>R: Decision versionnee
  R->>T: Creer obligation
  T-->>R: Reference obligation
  Note over R,T: Transaction locale + audit
```

## 11. Modèle de persistance et concurrence

PostgreSQL est la source de vérité. UUID techniques, références métier uniques par institution, FK et contraintes CHECK. Selon ADR-0002, les montants et écarts monétaires utilisent NUMERIC(24,8), les taux de change NUMERIC(30,12) ; BigDecimal côté Java, décimaux transmis comme chaînes JSON et validés avant écriture. Instant UTC pour traces et LocalDate pour dates métier ; calendrier et fuseau explicites pour échéances.

Version optimiste pour dossiers et règles ; verrou pessimiste ciblé pour soldes, quotas et obligations. Ordre stable de verrouillage pour limiter les deadlocks. En cas de conflit retourner HTTP 409, ne pas écraser silencieusement. Les transactions sont courtes et sans appels réseau.

Flyway : migrations immuables, compte dédié, tests base vide et mise à niveau. Les seeds fictifs sont isolés. Les sauvegardes couvrent DB, documents, configuration IAM et secrets selon procédure distincte. Tester la restauration et la cohérence des références documentaires.

## 12. API et intégrations

REST /api/v1 ; OpenAPI versionné. Erreurs structurées application/problem+json avec code métier et correlationId, sans stack trace. Pagination bornée, filtres autorisés, contrôle d'accès sur chaque objet et export. Les endpoints de transition sont explicites ; pas de PATCH générique permettant de modifier l'état ou le Checker.

Pour commandes rejouables, Idempotency-Key liée à l'institution, opération et empreinte du contenu ; même clé et même contenu retourne le résultat antérieur, contenu différent retourne 409. Les messages entrants ont un identifiant externe unique, inbox persistante et statut de traitement. Les retries ne doublent pas les opérations.

Les simulateurs utilisent des contrats distincts et des identifiants fictifs. Les adaptateurs réels futurs nécessiteront contrats BEAC, authentification mutuelle selon exigences, mapping, tests de certification et rapprochement. Aucun accès réseau aux systèmes réels dans le POC.

## 13. Frontend et sécurité

Angular : core pour session, guards, interceptors et erreurs ; shared pour composants réutilisables ; features par domaine ; layouts par portail. Lazy loading des features. Les guards améliorent l'ergonomie mais ne remplacent jamais l'autorisation serveur. Les formulaires affichent unités, versions et erreurs métier ; les décisions sensibles demandent confirmation et motif.

Keycloak : MFA, comptes nominatifs, rôles minimaux, sessions courtes. Le backend applique rôle + institution + pays + état + action. Les recherches, téléchargements, projections et exports sont filtrés. CORS restrictif, CSP, validation des entrées, limites de taille et de débit, protection des fichiers et secrets hors Git. Les fichiers sont privés et téléchargés via autorisation serveur ; quarantaine et contrôle de type.

L'administration réglementaire présente diff avant/après, simulation, empreinte, date d'effet et historique. Le Checker ne peut éditer le contenu qu'il approuve. Le portail audit est en lecture seule. Tous les écrans et exports indiquent POC – données fictives.

## 14. Déploiement et exploitation du POC

Droplet DigitalOcean : Nginx seul exposé sur 443 ; SSH restreint aux administrateurs, accès par clé. Réseau Docker privé pour backend, PostgreSQL, Keycloak, simulateurs et SMTP de test. Volumes persistants ; sauvegardes chiffrées hors instance ; secrets injectés au runtime. Le serveur unique est un point de défaillance accepté pour démonstration, non pour production.

CI : compilation Maven et npm ci, tests unitaires et intégration, vérification Modulith, scans dépendances et images, SBOM, construction d'images versionnées. Déploiement après sauvegarde et validation Flyway ; rollback applicatif seulement si schéma compatible. Restaurer selon procédure si migration irréversible.

Observabilité : Actuator protégé, métriques de latence et erreurs, backlog outbox, activation réglementaire, saturation DB, espace disque, état sauvegardes. Logs structurés avec correlationId et sans secrets. Les endpoints de gestion ne sont pas publics.

## 15. Évolution vers la production

Conserver modules, contrats, règles, tests et migrations. Remplacer simulateurs par adaptateurs certifiés ; stockage privé par service institutionnel ; IAM par fédération si requise. Séparer DB, frontend et backend ; haute disponibilité, WAF, gestion centralisée des secrets, SIEM, sauvegarde et PRA selon exigences validées. Définir RPO/RTO, charge, localisation et rétention avec la BEAC avant dimensionnement.

Extraire un module uniquement si une contrainte mesurée de charge, isolation ou cycle de livraison le justifie. Définir propriété des données, API, événements, stratégie de migration et cohérence avant extraction. L'audit atomique local doit être préservé dans chaque service ; ne pas remplacer une transaction locale par un appel distant fragile.

Le POC ne démontre ni disponibilité institutionnelle ni conformité réglementaire réelle. Une revue d'architecture, une analyse de menace, des tests de charge, un audit sécurité et une recette institutionnelle sont nécessaires.

## 16. ADR, traçabilité et critères de recette

ADR-001 : monolithe modulaire plutôt que microservices ; réexaminer sur métriques. ADR-002 : PostgreSQL transactionnel et outbox plutôt que broker obligatoire. ADR-003 : DSL déclarative bornée ; comparer DMN/Drools avant extension. ADR-004 : OIDC PKCE et jetons en mémoire ; évaluer BFF si besoin. ADR-005 : stockage abstrait et simulateurs ; remplacer lors de l'intégration réelle.

ARC-REG-01 → TEC-050 à 055 : changement de taux, seuil, délai et exemption sans redéploiement ; conflit bloqué et historique reproductible. ARC-REG-02 → TEC-060 à 062 : auto-approbation refusée, concurrence et activation future testées. ARC-AUD-01 → F09 bis : rollback sur panne audit, traces de refus et contrôle d'accès. ARC-NOT-01 → F11 : panne SMTP, reprise, déduplication et statut vérifiés.

Recette architecture : ApplicationModules.verify(), tests de cloisonnement, tests Testcontainers sur transactions et concurrence, Playwright sur Maker-Checker, simulation de panne et restauration. Aucun test n'est réputé réussi avant exécution. Les ADR, contrats détaillés, MCD/MPD et scripts restent à compléter dans les documents suivants.
