# SIGEC — Cahier des charges techniques détaillé

Version 1.0 | 26 décembre 2026 | Projet pour validation

Référence : Document 01 V1.1 — Initiative privée précontractuelle.

## Sommaire

1. Objet, portée et gouvernance
2. Socle technologique et dépendances
3. Architecture et frontières métier
4. Modèle de données et transactions
5. Identité, habilitations et cloisonnement
6. Moteur réglementaire : modèle et paramétrage
7. Moteur réglementaire : résolution et calcul
8. Gouvernance réglementaire et double validation
9. Audit transversal et intégrité
10. Notifications email et outbox
11. Workflows et intégrité des opérations financières
12. Contrats API et interconnexion
13. Frontend institutionnel
14. Documents, reporting et données de démonstration
15. Infrastructure POC et déploiement
16. Sécurité applicative et exploitation
17. Qualité, CI/CD et tests
18. Traçabilité et critères de livraison

## 1. Objet, portée et gouvernance

TEC-001 — Le document 01 V1.1 fixe le périmètre fonctionnel. Ce document définit les exigences techniques P0 sauf mention P1. Le propriétaire valide les arbitrages; le responsable technique valide les ADR, les tests et la sécurité. Aucun système BEAC réel ni données réelles ne sont autorisés. Les interfaces portent la mention POC – données fictives.

TEC-002 — Toute divergence est enregistrée dans un ADR avec alternatives, impacts et décision. Les règles réglementaires réelles et les standards internes BEAC restent à confirmer. Le POC ne constitue ni une homologation ni une capacité de production démontrée.

Acceptation : matrice de traçabilité maintenue dans Git; aucune exigence P0 supprimée sans décision explicite.

## 2. Socle technologique et dépendances

TEC-010 — Java 21 LTS, Spring Boot et Spring Modulith compatibles, Maven Wrapper, Angular et TypeScript compatibles, Angular Material, PostgreSQL, Flyway, Keycloak, Nginx, Docker Compose. Redis facultatif; ne jamais l'utiliser comme source de vérité financière. ECharts pour graphiques, JasperReports P1 pour rapports avancés.

TEC-011 — Figer les versions supportées dans un ADR et les fichiers de build; utiliser npm ci, lockfile et images versionnées par digest après qualification. Vérifier les matrices Java/Spring/Modulith et Angular/Node/TypeScript. Inventorier licences et composants via SBOM; aucune dépendance abandonnée ou vulnérabilité critique exploitable non traitée.

Acceptation : compilation et tests depuis clone vierge; même artefact promu entre environnements. Les versions exactes ne sont pas encore qualifiées.

## 3. Architecture et frontières métier

TEC-020 — Monolithe modulaire déployé en un backend; frontend indépendant. Modules par domaine : référentiels, institutions, accès, domiciliation, transferts, rapatriement, rétrocession, allocation, conformité, workflow, réglementation, documents, rapprochement, audit, notifications, reporting, intégration. Chaque module expose une API Java publique limitée; les autres packages sont internes.

TEC-021 — Dans chaque domaine : domain (entités et invariants), application (cas d'utilisation et ports), adapters.in (REST), adapters.out (JPA, SMTP, stockage). Les dépendances pointent vers le métier. Aucun accès direct aux repositories d'un autre module; utiliser interfaces ou événements. Spring Modulith vérifie les cycles et frontières.

TEC-022 — Les transactions locales restent atomiques; l'extraction future d'un service nécessite ADR, propriété des données et stratégie de cohérence. Ne pas introduire Kafka ou Kubernetes sans besoin mesuré.

Acceptation : test ApplicationModules.verify() réussi; aucun cycle ni dépendance interdite.

## 4. Modèle de données et transactions

TEC-030 — PostgreSQL : UUID pour identifiants techniques, références métier uniques par institution, clés étrangères, NOT NULL, contraintes CHECK et index sur institution, état, date et références. Selon ADR-0002, utiliser NUMERIC(24,8) pour les montants et écarts monétaires, NUMERIC(30,12) pour les taux de change ; BigDecimal côté Java, jamais float/double pour calcul financier. Valider la précision et la capacité avant écriture pour éviter l'arrondi implicite de PostgreSQL. La précision de calcul, l'arrondi et la date de référence applicables sont versionnés et configurables. Représenter montants et taux en chaînes décimales JSON pour éviter la perte de précision JavaScript.

TEC-031 — Instant UTC pour événements, LocalDate pour dates métier; fuseau explicite pour échéances et affichage. Version optimiste sur agrégats; verrouillage ciblé des soldes et bases de rétrocession lors des décisions concurrentes. Les contraintes DB complètent les validations serveur.

TEC-032 — Flyway : migrations immuables, testées sur base vide et base précédente; données fictives dans profil séparé. Aucun ddl-auto update en environnement partagé. Compte migration distinct du compte applicatif.

Acceptation : deux approbations concurrentes ne dépassent pas le plafond; restauration et migration reproductibles.

## 5. Identité, habilitations et cloisonnement

TEC-040 — Keycloak OIDC Authorization Code + PKCE pour Angular; API Spring Security Resource Server vérifie signature, issuer, audience, expiration. MFA obligatoire pour comptes interactifs de démo; tokens courts, politique de révocation documentée. Ne pas stocker les tokens dans localStorage; privilégier mémoire ou BFF sécurisé selon ADR.

TEC-041 — Autorisation serveur par rôle, institution, pays, action et état; dériver le périmètre de l'identité et des affectations fiables, jamais d'un champ fourni par le client. Filtrer listes, agrégats, exports, fichiers et accès par identifiant. Les comptes techniques ont scopes minimaux; les rôles administratifs ne donnent pas automatiquement accès métier.

TEC-042 — Le maker-checker compare l'identifiant stable de personne, pas seulement le rôle ou le nom de connexion; interdire comptes partagés et cumul permettant auto-approbation. Les modifications d'affectations sont auditées. Prévoir contrôle des sessions après désactivation.

Acceptation : tests AC-ACC-01 à 03, accès direct inter-institution refusé, JWT invalide refusé, auto-validation refusée même avec deux rôles.

## 6. Moteur réglementaire : modèle et paramétrage

TEC-050 — Module sigec-regulatory-engine : RuleDefinition, RuleVersion, RuleScope, RuleParameter, RuleCondition, RuleDecision, LegalReference, RuleApproval, RuleExecution. Chaque version contient autorité, texte/article, dates d'effet, date de fin, priorité, conditions, exemptions, formule, paramètres typés, auteur, approbateur, empreinte et état.

TEC-051 — Catalogue administrable : taux, plafonds, délais, assiettes, devises, calendriers, documents requis, catégories, exemptions, niveaux de validation, alertes, barèmes et formats configurables. Les valeurs fictives sont des données de seed, jamais des constantes métier. Les invariants techniques de sécurité et d'intégrité ne sont pas désactivables par paramétrage.

TEC-052 — Utiliser une DSL déclarative bornée (JSON typé, opérateurs autorisés, tables de décision) pour le POC; évaluer Drools/DMN dans un ADR avant extension. Interdire exécution de Java, SQL, scripts, accès réseau ou fichiers depuis les règles. Valider types, unités, bornes, divisions par zéro, profondeur et coût d'évaluation. Les nouvelles primitives métier peuvent nécessiter une évolution logicielle.

Acceptation : modifier taux, délai, seuil et exemption sans redéploiement; refuser formule interdite; aucun paramètre réglementaire actif en constante source.

## 7. Moteur réglementaire : résolution et calcul

TEC-053 — Entrées : type opération, institution, pays, devise, catégorie, date métier et données nécessaires. Résoudre uniquement les versions approuvées applicables à cette date; appliquer priorité et spécificité explicitement configurées. En cas de conflit ambigu ou absence de règle, bloquer et produire une anomalie explicite. Ne jamais choisir silencieusement la dernière version.

TEC-054 — Conserver avec chaque décision : identifiants des versions, empreinte, entrées minimales, résultat, unités, mode d'arrondi, date de référence, version du moteur. Le recalcul historique utilise ces références et non la règle actuelle. Toute correction rétroactive est un dossier correctif audité, jamais une réécriture silencieuse.

TEC-055 — Simulation sans mutation métier : comparer ancienne et nouvelle règle sur données synthétiques, présenter écarts, cas bloqués et couverture. Associer le rapport à l'empreinte de la version soumise. Cache éventuel indexé par version et invalidé à activation; la DB reste autorité.

Acceptation : T11/T16, changement futur sans effet prématuré, résultats historiques identiques, chevauchement ambigu refusé.

## 8. Gouvernance réglementaire et double validation

TEC-060 — États : BROUILLON, SOUMIS, APPROUVE_PROGRAMME, ACTIF, REJETE, RETIRE, EXPIRE. Toute création, modification, suspension, retrait ou réactivation suit une demande versionnée et un second validateur distinct. Une version active est immuable; toute correction crée une nouvelle version. Le rejet exige motif; une modification du contenu soumis invalide la validation et impose nouvelle soumission.

TEC-061 — La soumission fige le contenu et son empreinte. L'approbation vérifie état, version, empreinte, habilitation et identité distincte dans une transaction. Aucun endpoint d'administration ni traitement batch ne contourne ces contrôles. L'activation automatique ne traite que les versions approuvées, à la date d'effet, avec verrou et idempotence. La résolution temporelle doit rester cohérente même si le job est retardé; signaler et bloquer en cas d'état incohérent.

TEC-062 — Les modifications de configuration du moteur et des destinataires obligatoires suivent elles aussi un contrôle renforcé; aucun super-administrateur applicatif ne peut s'auto-approuver. Les interventions DBA exceptionnelles sont hors workflow applicatif mais journalisées et contrôlées séparément.

Acceptation : T14, auto-approbation refusée, conflit concurrent HTTP 409, changement après soumission non approuvable, activation et retrait historisés.

## 9. Audit transversal et intégrité

TEC-070 — Toute mutation persistante métier ou administrative, y compris API, batch, import, suppression logique, affectation, paramétrage, reset et correction, produit un événement audit. Capturer aussi authentifications, refus d'accès, exports, consultations d'audit et opérations de maintenance selon source. Les événements externes Keycloak/OS/DB sont collectés séparément; leur atomicité avec une transaction métier n'est pas présumée.

TEC-071 — Schéma audit_event : event_id, occurred_at UTC, actor_id/type, role, institution, action, resource_type/id, before_json, after_json, reason, outcome, correlation_id, source, version. Masquer secrets, tokens et données non nécessaires; pour fichiers conserver identifiant, empreinte et métadonnées, pas le contenu. Pour traitement automatique identifier service et déclencheur.

TEC-072 — Insérer audit_event dans la même transaction PostgreSQL que la mutation; exception d'audit entraîne rollback. Ne pas utiliser un simple listener asynchrone pour l'audit obligatoire. Les refus et échecs sont consignés via canal séparé sans prétendre que la mutation a réussi. Les tables d'audit sont append-only pour les comptes applicatifs; aucun UPDATE/DELETE/TRUNCATE. Les opérations d'infrastructure privilégiées nécessitent journal externe et contrôle d'accès. Une chaîne d'empreintes ou export signé vers stockage indépendant est recommandée pour détecter l'altération; ne pas prétendre à l'inviolabilité face à un DBA privilégié.

TEC-073 — Recherche paginée par date, acteur, objet et corrélation, accès auditeur limité au périmètre. Conservation configurable selon politique validée; aucune purge ordinaire au POC. Reset des données fictives conserve les journaux et les identifiants de corrélation.

Acceptation : T13, rollback sur panne audit, refus modification journal, comparaison avant/après et traçabilité reset.

## 10. Notifications email et outbox

TEC-080 — Enregistrer notification_outbox dans la transaction de soumission, rejet, approbation, programmation, activation, retrait ou échec métier nécessitant alerte. Contenu : event_id, type, rule_version, recipients, template_version, correlation_id, status, attempts, next_attempt_at, last_error. Destinataires issus des rôles et listes autorisées; modèles versionnés; événements réglementaires obligatoires non désactivables par un administrateur ordinaire.

TEC-081 — Worker asynchrone réclame les messages par verrou ou bail, envoie via SMTP de test, puis marque ACCEPTED_SMTP ou RETRY/FAILED. Backoff borné et file d'échec; reprise manuelle autorisée et auditée. Identifiant stable de message et déduplication locale. SMTP ne garantit pas exactement une livraison : après crash entre acceptation et mise à jour, doublon possible; documenter cette limite. Ne pas confondre acceptation SMTP et lecture ou livraison finale.

TEC-082 — L'échec SMTP ne doit pas annuler une décision déjà validée; l'échec de création de l'outbox annule la mutation. Alerte interne indépendante du SMTP en cas de panne. Aucun secret ni données sensibles dans sujet ou corps; lien authentifié vers la règle. Mailpit ou équivalent isolé, aucune adresse réelle.

Acceptation : T15, panne SMTP puis reprise, événements obligatoires présents, aucun envoi externe réel, aucune duplication de décision.

## 11. Workflows et intégrité des opérations financières

TEC-090 — Machine d'états explicite pour F02–F06; commandes distinctes create, submit, return, transmit, recommend, approve, reject, cancel. Vérifier transitions et séparation des tâches côté serveur. États de décision séparés du règlement simulé. Les corrections créent versions liées.

TEC-091 — Les cumuls de rapatriement, transferts, allocations et bases de rétrocession utilisent uniquement les états admissibles définis par les règles. Contrôler devise et solde dans la transaction; verrouiller l'agrégat parent pour empêcher dépassements. Les références externes et clés d'idempotence sont uniques par périmètre.

TEC-092 — Les alertes d'échéance sont produites par job idempotent, avec date de référence explicite et règle versionnée; pas de double alerte ouverte pour même condition. Le rapprochement compare références, devise, montant et tolérance paramétrée; écart crée anomalie, jamais paiement réel.

Acceptation : T02–T08, encaissements partiels, dépassement, doublon, retard et écart simulé.

## 12. Contrats API et interconnexion

TEC-100 — REST JSON UTF-8 sous /api/v1. OpenAPI versionné, DTO distincts des entités, validation Bean Validation, pagination bornée, filtres autorisés, erreurs application/problem+json avec code métier et correlationId. HTTP 401/403/404 selon politique anti-divulgation, 409 pour conflits, 422 pour règle métier invalide. Ne jamais retourner stack trace.

TEC-101 — Endpoints indicatifs : /domiciliations, /transfers, /repatriations, /retrocessions, /allocations, /rules, /rules/{id}/versions, /rule-versions/{id}/submit, /approve, /simulate, /audit-events, /notifications. Les décisions sont des commandes POST, pas des PATCH arbitraires d'état. If-Match ou version explicite pour concurrence.

TEC-102 — Idempotency-Key sur écritures externes : conserver empreinte requête et résultat dans même transaction; même clé avec contenu différent = 409. Adaptateurs simulés CBS, banque centrale, douanes et règlement; timeouts, retries bornés uniquement si sûrs, journal de corrélation. Aucun accès réseau réel institutionnel.

Acceptation : contrat OpenAPI validé, tests de compatibilité, rejeu sans double mutation, simulation indisponibilité externe.

## 13. Frontend institutionnel

TEC-110 — Angular organisé par features, core, shared et layouts. Angular Material, navigation par rôle, formulaires réactifs, i18n français par défaut et clés anglaises. Guards frontend uniquement ergonomiques; autorisation serveur impérative. Ne pas afficher données d'une institution dans caches partagés.

TEC-111 — Console règles : liste et filtres, éditeur typé, comparaison avant/après, simulation, soumission, approbation distincte, historique, dates d'effet et statut email. Console audit : recherche, détail avant/après masqué et export contrôlé. Actions impossibles désactivées avec explication.

TEC-112 — Afficher devise, fuseau, état et référence; erreurs accessibles, navigation clavier, contraste et confirmation des actions sensibles. Ne pas calculer les montants réglementaires de référence dans le navigateur; afficher résultat serveur. Mention POC sur écrans et exports.

Acceptation : Playwright parcours banque, national, régional, maker/checker et audit; tests accès direct et affichage mobile raisonnable.

## 14. Documents, reporting et données de démonstration

TEC-120 — Stockage privé via port objet compatible S3 ou adaptateur local isolé. Limite POC 10 Mo configurable; vérifier type réel, extension, taille, nom neutralisé; analyse antivirus avant disponibilité si exigée. Autorisation à chaque téléchargement; URL signée courte si nécessaire. Empreinte SHA-256 et versions de pièces.

TEC-121 — Dashboard agrège uniquement dossiers autorisés et états admissibles; conversion datée, devise de restitution explicite. Export CSV P0 avec protection injection tableur; PDF/XLSX avancés P1. Exports audités et limites de volume. Aucun fichier public permanent.

TEC-122 — Seeds déterministes : six pays, deux institutions fictives par pays, rôles distincts, scénarios T01–T16, taux fictifs 70/80 % et délais fictifs. Aucun nom réel de client. Reset autorisé, confirmé et audité; préserver audit et empêcher accès concurrent pendant reset.

Acceptation : T09, AC-DOC-01, rapprochement agrégats avec données sources et absence de fuite.

## 15. Infrastructure POC et déploiement

TEC-130 — Droplet Ubuntu 24.04 LTS proposé, 4 vCPU/8 Go/160 Go à confirmer par mesure. Docker Compose : nginx, frontend, backend, postgres, keycloak, smtp-test, stockage si nécessaire. Réseaux edge et internal; seuls 80/443 publics, SSH limité aux IP autorisées et clés. PostgreSQL, Keycloak admin et SMTP test non exposés publiquement.

TEC-131 — TLS valide, redirection HTTPS, headers de sécurité, CORS restrictif, limitation débit, tailles requêtes et timeouts. Conteneurs non-root lorsque possible, volumes persistants, healthchecks, limites mémoire, rotation logs. Secrets via fichiers protégés ou gestionnaire, jamais Git; .env.example sans secrets. Compte DigitalOcean et domaine sous contrôle du propriétaire.

TEC-132 — Déploiement par artefact immuable : sauvegarde, migrations, démarrage, smoke tests, vérification, rollback applicatif compatible schéma. Pas de rollback destructif DB automatique. Environnement dev distinct du POC. Production future selon exigences BEAC; pas de Kubernetes/HA obligatoire au POC.

Acceptation : installation reproductible sur serveur vierge, scan ports, TLS, redémarrage sans perte, smoke tests. Aucun serveur n'est provisionné par ce document.

## 16. Sécurité applicative et exploitation

TEC-140 — Menaces : accès inter-institution, auto-approbation, injection, vol de session, modification de règle, falsification audit, fuite de fichiers et secrets. Contrôles : requêtes paramétrées, validation serveur, CSP, CSRF si cookies, CORS strict, MFA, moindre privilège, rate limiting et tests négatifs. Les secrets sont exclus des logs et exports.

TEC-141 — Logs structurés avec correlationId, métriques Actuator protégées, santé DB, latence, erreurs, saturation, backlog outbox et échec activation. Alertes internes et procédure d'incident. Ne pas exposer endpoints management sensibles.

TEC-142 — Sauvegarde quotidienne chiffrée hors Droplet : DB, documents, configuration IAM et paramètres nécessaires; clés séparées. Cibles RPO 24 h/RTO 4 h à mesurer. Restaurer dans environnement isolé, vérifier audit et règles, puis scénarios critiques. Conservation et résidence définitives à valider avec BEAC.

Acceptation : restauration chronométrée, aucun secret dans logs, contrôles d'accès et scans de dépendances réussis.

## 17. Qualité, CI/CD et tests

TEC-150 — Pipeline : compilation Maven, tests JUnit, Testcontainers PostgreSQL, vérification Modulith, lint Angular, npm ci/build, tests Playwright, scan secrets/SCA, SBOM, build images, publication privée, déploiement manuel approuvé. Protéger branche principale, revue de code et historique Git. Les tests critiques ne peuvent être désactivés pour accélérer livraison.

TEC-151 — Tests unitaires sur calculs, arrondis, conditions et transitions; intégration sur transactions, concurrence, audit rollback, outbox et isolation; E2E sur profils distincts. T13–T16 bloquants. Tester règles sans redéploiement, version future, conflits, auto-approbation, SMTP en panne, reset et accès croisé. Cible indicative 80 % de couverture branches du cœur réglementaire et financier; la couverture ne remplace pas les cas critiques.

TEC-152 — Charge indicative : 20 utilisateurs simultanés, 10 000 dossiers, p95 consultations courantes < 2 s hors réseau externe, sur environnement documenté; mesurer erreurs, CPU, mémoire et DB. Aucun engagement production. Exports lourds hors cible.

Acceptation : rapport CI, résultats mesurés, aucune anomalie critique ouverte, preuves de recette et limites documentées.

## 18. Traçabilité et critères de livraison

F01 / TEC-030,040 : référentiels, isolation ; T01. F02–F06 / TEC-090,091 : opérations et soldes ; T02–T07. F07 / TEC-092 : alertes ; T06. F08 / TEC-121 : reporting ; T09. F09 et F09 bis / TEC-070–073 : audit ; T10,T13. F10 / TEC-100–102 : intégration ; T08. F11 / TEC-050–062,080–082 : réglementation, maker-checker, emails ; T11,T14–T16. Exploitation / TEC-130–152 : restauration et performance ; T12.

TEC-160 — Livraison : code privé, README, AGENTS.md, ADR, migrations, seeds, OpenAPI, Compose, tests et rapports, guide déploiement, guide démonstration. Aucune fonctionnalité P0 déclarée terminée sans preuve. Le propriétaire valide la recette; les exigences BEAC réelles restent ouvertes.

Plan cible : J1–4 socle/audit; J5–8 IAM/workflow/règles/outbox; J9–13 opérations; J14–17 conformité/reporting; J18–20 simulateurs/recette. Replanifier si nécessaire; réduire P1 avant tout contrôle P0. Les documents 03–16 restent à détailler.

Décisions ouvertes : versions exactes, DSL/DMN, stockage objet, politique de conservation, IAM institutionnel, standards d'interconnexion et capacité réelle. Aucun code, test ou déploiement n'a été exécuté dans cette livraison documentaire.
