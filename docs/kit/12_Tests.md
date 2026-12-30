# SIGEC — Document 12 : Stratégie et référentiel des tests

Version 1.0 | 26 décembre 2026 | Projet pour validation

## 1. Objet et périmètre

Le référentiel couvre le POC évolutif, sans données réelles ni règlement financier réel. Les documents 01 V1.1 et 02 à 11 V1.0 sont les références. Les identifiants T01–T16 du document 01 priment sur l'ancienne ébauche du document 12. Les tests ST01–ST20 du document 10 sont conservés. Les valeurs 70 %, 80 % et les délais d'exemple ne constituent pas des dispositions légales.
Le propriétaire produit accepte les résultats fonctionnels ; le responsable technique atteste les résultats CI ; le responsable sécurité valide les contrôles et exceptions ; un vérificateur distinct examine les preuves. Codex produit les tests, mais ne prononce pas seul la recette.

## 2. Niveaux de test et outillage

Unitaires : JUnit 5, Mockito pour ports externes, tests paramétrés et horloge injectée. Frontend : runner compatible avec la version Angular épinglée, tests de composants et services HTTP. Intégration : Testcontainers PostgreSQL réel, Flyway depuis base vide et depuis version précédente ; ne pas substituer H2 aux contraintes PostgreSQL. Architecture : Spring Modulith et ArchUnit, interdiction d'accès direct aux repositories d'un autre module.
Contrats : REST Assured et validation OpenAPI 3.1 ; Schemathesis en environnement isolé, avec comptes de test. E2E : Playwright avec Keycloak et MFA de test, sans contournement des contrôles. Performance : k6. Sécurité : ZAP sur environnement autorisé, Trivy, SCA, SAST, scan secrets. JaCoCo pour couverture ; SonarQube facultatif. Mailpit pour SMTP. Les versions et licences des outils sont à épingler dans une ADR.

## 3. Environnements et données

Local : tests rapides, dépendances conteneurisées. CI : base et IAM jetables, identités distinctes, secrets éphémères. Recette : mêmes images que le POC, données synthétiques, stockage et SMTP isolés. Démonstration : accès restreint, aucun scan intrusif ni test destructif. Les tests de restauration et de charge utilisent un environnement séparé.
Fixtures déterministes : deux banques du même pays, une autre d'un autre pays, profils siège/national/banque, deux comptes pour une même personne, Checker indépendant, client machine, compte révoqué. Horloge fixe UTC et dates métier explicites ; EUR, USD, XAF ; taux fictifs et calendrier synthétique. Chaque exécution reçoit un runId ; aucune suppression des traces d'un environnement partagé. Les jeux définitifs seront livrés au document 13.

## 4. Calculs financiers et moteur réglementaire

Utiliser BigDecimal et chaînes décimales ; tester arrondi, bornes, taux inversé, devise inconnue, division par zéro, précision excessive, calendrier ouvré et date d'effet [début, fin). Selon ADR-0002, montants et écarts monétaires sont en NUMERIC(24,8), taux de change en NUMERIC(30,12). Tester chaque représentation de bout en bout et refuser les valeurs hors capacité ou précision avant écriture, sans arrondi silencieux.
Cas nominal : export 1 000 000 EUR, recettes 600 000 et 400 000 EUR, rétrocession fictive 420 000 et 280 000 EUR. Total 700 000 EUR. Une nouvelle version à 80 % ne réécrit pas ces décisions. Pour un nouveau dossier comparable, résultat 800 000 EUR. Tester exemptions, priorités, conflits, absence de règle, changement concurrent et reproduction historique avec empreinte des faits et version moteur. Le catalogue RM est repris dans l'annexe de recette.

## 5. Transactions, audit et Maker-Checker

Injecter une erreur de persistance audit et une erreur d'insertion outbox avant commit ; vérifier dans une nouvelle transaction l'absence de mutation, décision, clé d'idempotence et notification. Une panne SMTP après commit ne doit pas annuler la décision. Tester refus UPDATE/DELETE/TRUNCATE par rôle runtime, reset contrôlé et conservation des preuves. Les logs de refus sont séparés de l'audit transactionnel.
Tester deux approbations concurrentes avec barrière de synchronisation, deux comptes d'une même personne, changement après soumission, digest différent, activation future et retrait. Une seule transition autorisée, aucune activation anticipée. Tester réservation de quota et consommation d'encaissement concurrentes ; somme des affectations inférieure ou égale au disponible.

## 6. API et intégrations

Valider statut, Content-Type, schéma, Location, ETag, pagination stable et erreurs RFC 9457. Toute commande POST requiert Idempotency-Key ; même clé et même corps retourne le résultat initial après contrôle des droits ; corps différent 409 ; clé isolée par client et institution. If-Match absent 428, obsolète 412 sur commande existante. Vérifier qu'un GET ne modifie rien. Tester 401, 403, 404 hors périmètre, 422 conflit réglementaire, 429 et 503.
Simulateurs CBS, banque centrale, douanes et règlement : timeout, indisponibilité, événement dupliqué, confirmation hors ordre, montant ou devise incohérents, identité machine incorrecte. Aucun appel réel. Contrôler unicité eventId, rapprochement, quarantaine, reprise et absence de double règlement. Les DTO encore génériques du document 08 doivent être affinés avant de déclarer le contrat conforme.

## 7. Interface et accessibilité

Tester chaque écran du catalogue UI : chargement, vide, erreur, données autorisées, navigation clavier, focus, libellés, contraste, zoom 200 %, français/anglais, format de date et devise. Les boutons masqués ne remplacent jamais les contrôles API. Tester session expirée pendant une saisie et changement de périmètre sans fuite de cache. Utiliser axe-core si compatible, compléter par vérification manuelle ; WCAG 2.2 AA est un objectif, pas une certification.
Parcours Playwright : connexion, export, validation, encaissement, rétrocession, consultation audit ; modification réglementaire avec deux sessions indépendantes ; refus d'accès banque concurrente. Les captures sont expurgées et les tokens exclus des traces.

## 8. Sécurité et résilience

Exécuter ST01–ST20 et compléter les tests de privilèges PostgreSQL, RLS, contexte de connexion réutilisé, injection, upload, export CSV, SSRF et révocation. Les scans sont limités aux systèmes explicitement autorisés. Vérifier MFA, issuer/audience, expiration, scope machine et absence de secrets dans les logs. Les protections V002 non implémentées sont des bloqueurs, pas des exceptions implicites.
Sauvegarder DB, IAM, documents et configuration ; restaurer sur environnement isolé. Mesurer RPO depuis dernier état récupérable et RTO depuis début d'incident jusqu'au service validé. Cibles POC : 24 h et 4 h. Vérifier hashes documents, audit, versions réglementaires et accès. Simuler redémarrage worker après acceptation SMTP : un doublon email est possible, mais jamais un doublon métier.

## 9. Performance et capacité

Hypothèse : Droplet 4 vCPU/8 Go, 10 000 dossiers synthétiques, 20 utilisateurs simultanés. Préparer un jeu stable ; échauffement 5 min, montée 5 min, plateau 20 min, retour 5 min. Mix proposé : 60 % listes/détails, 20 % dashboards, 15 % commandes sur dossiers distincts, 5 % simulations. Mesurer p50/p95/p99, débit, erreurs, CPU, RAM, pool DB, disque et retard outbox.
Critère initial : p95 inférieur à 2 s pour lectures simples, erreurs techniques inattendues inférieures à 1 % (objectif proposé), zéro violation d'intégrité. Exclure les refus métier attendus du taux d'erreur technique mais les rapporter séparément. Trois exécutions reproductibles ; conserver la configuration et les résultats bruts. Les objectifs des commandes et rapports lourds seront fixés après baseline. Ne pas extrapoler à la production.

## 10. Pipeline CI/CD et portes qualité

Pull request : compilation, lint, unitaires, architecture, scan secrets et dépendances. Branche principale : intégration PostgreSQL, migrations, contrats, build images et SBOM. Release candidate : E2E, sécurité, charge, restauration et recette manuelle. Publier JUnit XML, couverture, rapports Playwright/k6, scans et manifeste image/digest. Ne jamais exposer secrets dans artefacts.
Cible proposée : couverture lignes 80 % et branches 70 % pour domaine réglementaire/financier ; couverture globale 70 % lignes. Les scénarios P0 restent obligatoires indépendamment de la couverture. Aucun test critique ignoré, aucun retry ne masque un échec intermittent. Une dérogation P1 doit être datée, motivée et approuvée. Aucun déploiement automatique du POC public sur pipeline rouge.

## 11. Gestion des anomalies et recette

Gravité S1 : fuite, corruption, contournement Maker-Checker, audit absent, calcul erroné ou indisponibilité majeure ; S2 : parcours essentiel bloqué ; S3 : défaut avec contournement acceptable ; S4 : cosmétique. Ticket : ID, test, version, environnement, étapes, attendu/observé, preuve expurgée, gravité, responsable et correction. Retester le défaut et la non-régression.
Statuts : NOT_RUN, PASS, FAIL, BLOCKED, NOT_APPLICABLE (justification et approbation). Un test bloqué ne vaut pas réussite. Sortie : tous P0 applicables PASS, T01–T16 et ST01–ST20 applicables réussis, aucun S1/S2 ouvert, aucune critique exploitable, restauration vérifiée, données fictives identifiées, validation écrite. Les fonctionnalités non implémentées sont désactivées et déclarées. Rapport final : totaux, taux de réussite sur exécutés, couverture sur applicables, défauts, risques résiduels, signatures.

## 12. Catalogue de recette

Les fiches suivantes sont des spécifications non exécutées. Les préconditions détaillées et données sont à compléter avec le document 13. Les priorités UI sont à confirmer selon le périmètre P0.

### T01 — Institutions et utilisateurs

Référence : Document 01 / T01 | Niveau : recette E2E | Priorité : P0

Actions : Créer deux banques et comptes ; tenter accès croisé par liste et ID

Attendu : Aucune donnée hors périmètre

Statut : NOT_RUN. Preuve : à renseigner.

### T02 — Domiciliation export

Référence : Document 01 / T02 | Niveau : recette E2E | Priorité : P0

Actions : Créer export 1 000 000 EUR, soumettre puis approuver par personne distincte

Attendu : Dossier approuvé, audit complet

Statut : NOT_RUN. Preuve : à renseigner.

### T03 — Rapatriement partiel

Référence : Document 01 / T03 | Niveau : recette E2E | Priorité : P0

Actions : Approuver 600 000 puis 400 000 EUR

Attendu : Solde 400 000 puis 0 EUR

Statut : NOT_RUN. Preuve : à renseigner.

### T04 — Rétrocession

Référence : Document 01 / T04 | Niveau : recette E2E | Priorité : P0

Actions : Appliquer taux fictif 70 % aux deux recettes ; rejouer

Attendu : 420 000 + 280 000 = 700 000 EUR, pas de double base

Statut : NOT_RUN. Preuve : à renseigner.

### T05 — Import et transfert

Référence : Document 01 / T05 | Niveau : recette E2E | Priorité : P0

Actions : Domicilier 50 000 EUR ; approuver 20 000 ; tenter 30 001

Attendu : Reliquat 30 000 EUR, dépassement refusé

Statut : NOT_RUN. Preuve : à renseigner.

### T06 — Retard

Référence : Document 01 / T06 | Niveau : recette E2E | Priorité : P0

Actions : Avancer horloge au-delà échéance avec solde positif ; exécuter deux fois

Attendu : Une seule alerte active

Statut : NOT_RUN. Preuve : à renseigner.

### T07 — Allocation

Référence : Document 01 / T07 | Niveau : recette E2E | Priorité : P0

Actions : Demander 100 000 USD ; accorder 60 000

Attendu : Reliquat 40 000 USD, quota exact

Statut : NOT_RUN. Preuve : à renseigner.

### T08 — Confirmation externe

Référence : Document 01 / T08 | Niveau : recette E2E | Priorité : P0

Actions : Rejouer eventId puis envoyer montant divergent

Attendu : Un traitement ; écart en quarantaine

Statut : NOT_RUN. Preuve : à renseigner.

### T09 — Dashboard

Référence : Document 01 / T09 | Niveau : recette E2E | Priorité : P0

Actions : Comparer agrégats et export aux dossiers autorisés

Attendu : Totaux exacts par devise et périmètre

Statut : NOT_RUN. Preuve : à renseigner.

### T10 — Contrôles transverses

Référence : Document 01 / T10 | Niveau : recette E2E | Priorité : P0

Actions : Auto-validation, accès direct interdit, décisions concurrentes

Attendu : Refus et une seule décision valide

Statut : NOT_RUN. Preuve : à renseigner.

### T11 — Historique

Référence : Document 01 / T11 | Niveau : recette E2E | Priorité : P0

Actions : Activer nouvelle version après décision historique

Attendu : Ancien calcul reproductible et inchangé

Statut : NOT_RUN. Preuve : à renseigner.

### T12 — Restauration

Référence : Document 01 / T12 | Niveau : recette E2E | Priorité : P0

Actions : Restaurer sauvegarde isolée et rejouer parcours critiques

Attendu : Données, IAM, documents et audit cohérents

Statut : NOT_RUN. Preuve : à renseigner.

### T13 — Audit exhaustif

Référence : Document 01 / T13 | Niveau : recette E2E | Priorité : P0

Actions : Créer, modifier, désactiver, importer, changer rôle, job ; injecter panne audit ; reset

Attendu : Avant/après et acteur ; rollback ; journal préservé

Statut : NOT_RUN. Preuve : à renseigner.

### T14 — Maker-Checker

Référence : Document 01 / T14 | Niveau : recette E2E | Priorité : P0

Actions : Soumettre 70→80 %, auto-approuver via deux comptes, approuver par tiers, activer à date, tenter modification et retrait

Attendu : Refus auto-approbation ; contenu figé ; activation datée ; retrait contrôlé

Statut : NOT_RUN. Preuve : à renseigner.

### T15 — Notifications

Référence : Document 01 / T15 | Niveau : recette E2E | Priorité : P0

Actions : Soumission, rejet, approbation, activation, retrait, échec ; couper SMTP puis rétablir

Attendu : Outbox durable, reprise, destinataires autorisés, aucun doublon métier

Statut : NOT_RUN. Preuve : à renseigner.

### T16 — Paramétrage

Référence : Document 01 / T16 | Niveau : recette E2E | Priorité : P0

Actions : Modifier seuil, délai, formule et exemption sans redéploiement ; tester conflit, absence et DSL interdit

Attendu : Nouvelles opérations conformes à version ; blocage sûr

Statut : NOT_RUN. Preuve : à renseigner.

### ST01 — Token invalide

Référence : Document 10 / ST01 | Niveau : sécurité | Priorité : P0

Actions : Tester absent, expiré, mauvais issuer/audience

Attendu : 401

Statut : NOT_RUN. Preuve : à renseigner.

### ST02 — Cloisonnement

Référence : Document 10 / ST02 | Niveau : sécurité | Priorité : P0

Actions : Accéder par ID, liste, export et document hors périmètre

Attendu : Aucune fuite

Statut : NOT_RUN. Preuve : à renseigner.

### ST03 — Identité stable

Référence : Document 10 / ST03 | Niveau : sécurité | Priorité : P0

Actions : Deux comptes même personne

Attendu : Auto-approbation refusée

Statut : NOT_RUN. Preuve : à renseigner.

### ST04 — Immuabilité

Référence : Document 10 / ST04 | Niveau : sécurité | Priorité : P0

Actions : Modifier version soumise ou active

Attendu : Refus

Statut : NOT_RUN. Preuve : à renseigner.

### ST05 — Atomicité

Référence : Document 10 / ST05 | Niveau : sécurité | Priorité : P0

Actions : Injecter panne audit et outbox

Attendu : Rollback intégral

Statut : NOT_RUN. Preuve : à renseigner.

### ST06 — SMTP

Référence : Document 10 / ST06 | Niveau : sécurité | Priorité : P0

Actions : Couper SMTP après commit

Attendu : Décision conservée, retry et alerte

Statut : NOT_RUN. Preuve : à renseigner.

### ST07 — Privilèges audit

Référence : Document 10 / ST07 | Niveau : sécurité | Priorité : P0

Actions : UPDATE/DELETE/TRUNCATE runtime

Attendu : Refus

Statut : NOT_RUN. Preuve : à renseigner.

### ST08 — Idempotence

Référence : Document 10 / ST08 | Niveau : sécurité | Priorité : P0

Actions : Rejeu identique puis corps différent

Attendu : Résultat initial puis 409

Statut : NOT_RUN. Preuve : à renseigner.

### ST09 — Concurrence

Référence : Document 10 / ST09 | Niveau : sécurité | Priorité : P0

Actions : Deux décisions simultanées

Attendu : Une seule valide

Statut : NOT_RUN. Preuve : à renseigner.

### ST10 — Injection

Référence : Document 10 / ST10 | Niveau : sécurité | Priorité : P0

Actions : SQL/XSS et champs inattendus

Attendu : Rejet ou échappement

Statut : NOT_RUN. Preuve : à renseigner.

### ST11 — Upload

Référence : Document 10 / ST11 | Niveau : sécurité | Priorité : P0

Actions : Fichier interdit ou hors périmètre

Attendu : Refus

Statut : NOT_RUN. Preuve : à renseigner.

### ST12 — RLS

Référence : Document 10 / ST12 | Niveau : sécurité | Priorité : P0

Actions : Contexte absent puis connexion réutilisée

Attendu : Aucune fuite

Statut : NOT_RUN. Preuve : à renseigner.

### ST13 — Révocation

Référence : Document 10 / ST13 | Niveau : sécurité | Priorité : P0

Actions : Désactiver compte puis accès sensible

Attendu : Refus

Statut : NOT_RUN. Preuve : à renseigner.

### ST14 — Ports

Référence : Document 10 / ST14 | Niveau : sécurité | Priorité : P0

Actions : Scanner Droplet autorisé

Attendu : Uniquement ports autorisés

Statut : NOT_RUN. Preuve : à renseigner.

### ST15 — Chaîne logicielle

Référence : Document 10 / ST15 | Niveau : sécurité | Priorité : P0

Actions : Scanner secrets et dépendances

Attendu : Aucun secret ni critique exploitable

Statut : NOT_RUN. Preuve : à renseigner.

### ST16 — Continuité

Référence : Document 10 / ST16 | Niveau : sécurité | Priorité : P0

Actions : Restaurer et mesurer

Attendu : RPO/RTO et cohérence vérifiés

Statut : NOT_RUN. Preuve : à renseigner.

### ST17 — Reset

Référence : Document 10 / ST17 | Niveau : sécurité | Priorité : P0

Actions : Réinitialiser fixtures

Attendu : Audit préservé

Statut : NOT_RUN. Preuve : à renseigner.

### ST18 — DSL

Référence : Document 10 / ST18 | Niveau : sécurité | Priorité : P0

Actions : Expression trop complexe ou contradictoire

Attendu : Blocage

Statut : NOT_RUN. Preuve : à renseigner.

### ST19 — CSV

Référence : Document 10 / ST19 | Niveau : sécurité | Priorité : P0

Actions : Exporter texte commençant par formule

Attendu : Aucune formule active

Statut : NOT_RUN. Preuve : à renseigner.

### ST20 — Interconnexion

Référence : Document 10 / ST20 | Niveau : sécurité | Priorité : P0

Actions : Message falsifié ou dupliqué

Attendu : Quarantaine ou idempotence

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REF-01 — Saisie de montant

Référence : Document 07 / RM-REF-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : 0 EUR refusé ; contrôler les entrées : Devise active, montant décimal

Attendu : Refuser montant nul ou négatif et devise inconnue.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REF-02 — Conversion

Référence : Document 07 / RM-REF-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Taux absent : blocage ; contrôler les entrées : Source, date, sens du taux, arrondi

Attendu : Exiger un taux positif approuvé et tracer sa référence.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REF-03 — Calcul échéance

Référence : Document 07 / RM-REF-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : Jour férié : report configuré ; contrôler les entrées : Calendrier versionné, jours ouvrés/calendaires, point de départ

Attendu : Calculer la date avec convention de report approuvée.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-ACC-01 — Toute commande ou lecture

Référence : Document 07 / RM-ACC-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Banque A ne lit pas B ; contrôler les entrées : Identité stable, rôle, institution, périmètre

Attendu : Refuser hors périmètre, même via API.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-ACC-02 — Validation

Référence : Document 07 / RM-ACC-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Même subject OIDC : refus ; contrôler les entrées : Auteur et approbateur

Attendu : Interdire auto-approbation même avec cumul de rôles.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-DOM-01 — Soumission

Référence : Document 07 / RM-DOM-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Seuil fictif 10 000 : tester égalité ; contrôler les entrées : Sens, montant, devise, catégorie, seuil, exemptions

Attendu : Déterminer obligation de domiciliation.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-DOM-02 — Soumission

Référence : Document 07 / RM-DOM-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Facture requise absente ; contrôler les entrées : Liste des pièces par catégorie, conditions

Attendu : Bloquer ou orienter vers examen selon règle.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-DOM-03 — Création/validation

Référence : Document 07 / RM-DOM-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : Délai modifié sans redéploiement ; contrôler les entrées : Date contrat, délai, calendrier

Attendu : Calculer échéance et enregistrer version.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-DOM-04 — Création

Référence : Document 07 / RM-DOM-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Doublon refusé ; contrôler les entrées : Institution, référence

Attendu : Unicité de référence par institution.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-DOM-05 — Transmission

Référence : Document 07 / RM-DOM-05 | Niveau : unitaire + intégration | Priorité : P0

Actions : Étape sautée refusée ; contrôler les entrées : Circuit, rôles, étapes

Attendu : Acheminer vers valideurs habilités.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-DOM-06 — Amendement

Référence : Document 07 / RM-DOM-06 | Niveau : unitaire + intégration | Priorité : P0

Actions : Montant amendé : nouvelle décision ; contrôler les entrées : Conditions, pièces, délais

Attendu : Réévaluer et soumettre nouvelle révision ; préserver historique.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-TRF-01 — Soumission

Référence : Document 07 / RM-TRF-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Destination fictive restreinte ; contrôler les entrées : Motif, destination, catégorie, plafonds, exemptions

Attendu : Décider admissibilité et pièces.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-TRF-02 — Rattachement

Référence : Document 07 / RM-TRF-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Dossier absent : blocage ; contrôler les entrées : Obligation de dossier, état, devise

Attendu : Exiger dossier approuvé si applicable.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-TRF-03 — Approbation

Référence : Document 07 / RM-TRF-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : 50 000 - 20 000 : reste 30 000 ; contrôler les entrées : Plafond autorisé, cumul approuvé, montant demandé

Attendu : Contrôler cumul sous verrou du dossier.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-TRF-04 — Confirmation externe

Référence : Document 07 / RM-TRF-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Rejeu sans double mouvement ; contrôler les entrées : Référence externe, empreinte, état

Attendu : Séparer décision et règlement simulé ; idempotence.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-TRF-05 — Instruction

Référence : Document 07 / RM-TRF-05 | Niveau : unitaire + intégration | Priorité : P0

Actions : Montant au-dessus du seuil : examen ; contrôler les entrées : Seuils, motif, circuit renforcé

Attendu : Orienter vers niveau habilité.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REP-01 — Domiciliation export approuvée

Référence : Document 07 / RM-REP-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Assiette 1 M, taux fictif 100 % ; contrôler les entrées : Assiette, taux obligatoire, exemptions

Attendu : Créer obligation selon règle.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REP-02 — Création obligation

Référence : Document 07 / RM-REP-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Délai fictif 30 jours ; contrôler les entrées : Date de référence, délai, calendrier

Attendu : Calculer échéance versionnée.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REP-03 — Approbation encaissement

Référence : Document 07 / RM-REP-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : 600 000 puis 400 000 : solde zéro ; contrôler les entrées : Montant, devise, dossier, référence externe

Attendu : Cumul des encaissements approuvés uniquement ; même devise P0.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REP-04 — Contrôle échéance

Référence : Document 07 / RM-REP-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Solde positif après échéance ; contrôler les entrées : Solde, date, tolérance, exemptions

Attendu : Créer alerte si condition de retard vraie.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REP-05 — Affectation

Référence : Document 07 / RM-REP-05 | Niveau : unitaire + intégration | Priorité : P0

Actions : Deux affectations concurrentes : une seule admissible ; contrôler les entrées : Encaissement, montant disponible

Attendu : Empêcher double affectation et signaler excédent.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RET-01 — Encaissement approuvé

Référence : Document 07 / RM-RET-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : 600 000 dont 100 000 exemptés : base 500 000 ; contrôler les entrées : Catégorie, devise, exemptions, assiette

Attendu : Déterminer base éligible.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RET-02 — Calcul obligation

Référence : Document 07 / RM-RET-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : 600 000 × 70 % = 420 000 ; contrôler les entrées : Base, formule, taux, précision, arrondi

Attendu : Calculer montant et conserver preuve.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RET-03 — Réservation base

Référence : Document 07 / RM-RET-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : Deux demandes sur même base : refus seconde ; contrôler les entrées : Encaissement, base déjà consommée

Attendu : Empêcher double consommation, verrouiller agrégat.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RET-04 — Création obligation

Référence : Document 07 / RM-RET-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Délai fictif modifiable ; contrôler les entrées : Date de référence, délai, calendrier

Attendu : Calculer échéance de rétrocession.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RET-05 — Confirmation

Référence : Document 07 / RM-RET-05 | Niveau : unitaire + intégration | Priorité : P0

Actions : Écart : anomalie ; contrôler les entrées : Montant confirmé, référence externe

Attendu : Rapprocher sans modifier la décision approuvée.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RET-06 — Nouvelle version

Référence : Document 07 / RM-RET-06 | Niveau : unitaire + intégration | Priorité : P0

Actions : 70 % puis 80 % : ancien calcul inchangé ; contrôler les entrées : Date effet, dispositions transitoires

Attendu : Appliquer aux nouveaux faits selon règle ; conserver historique.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-FX-01 — Soumission

Référence : Document 07 / RM-FX-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Motif non éligible : refus motivé ; contrôler les entrées : Motifs, catégories, pièces, critères

Attendu : Déterminer admissibilité.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-FX-02 — Instruction

Référence : Document 07 / RM-FX-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Quota insuffisant : examen ; contrôler les entrées : Quota, période, devise, priorité

Attendu : Contrôler disponibilité simulée sous verrou.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-FX-03 — Décision

Référence : Document 07 / RM-FX-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : 100 000 USD / 60 000 : reliquat 40 000 ; contrôler les entrées : Demandé, accordé

Attendu : 0 ≤ accordé ≤ demandé ; rejet ou accord partiel motivé.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-FX-04 — Décision

Référence : Document 07 / RM-FX-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Accord expiré : contrôle ; contrôler les entrées : Durée validité, calendrier

Attendu : Calculer expiration de l’accord.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-FX-05 — Confirmation

Référence : Document 07 / RM-FX-05 | Niveau : unitaire + intégration | Priorité : P0

Actions : Rejeu idempotent ; contrôler les entrées : Référence, décision, montant

Attendu : Aucun débit réel ; rapprochement simulé.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-CMP-01 — Contrôle périodique

Référence : Document 07 / RM-CMP-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Retard détecté ; contrôler les entrées : Critères, gravité, tolérances

Attendu : Détecter anomalies et créer alerte.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-CMP-02 — Création alerte

Référence : Document 07 / RM-CMP-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Deux exécutions : une alerte ; contrôler les entrées : Dossier, type, règle

Attendu : Une alerte active par combinaison ; réouverture motivée.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-CMP-03 — Analyse

Référence : Document 07 / RM-CMP-03 | Niveau : unitaire + intégration | Priorité : P1

Actions : Score au seuil : décision configurée ; contrôler les entrées : Critères, pondérations, seuils

Attendu : Calculer score explicable ; aucune sanction automatique P0.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RPT-01 — Production rapport

Référence : Document 07 / RM-RPT-01 | Niveau : unitaire + intégration | Priorité : P1

Actions : Changement fréquence sans code ; contrôler les entrées : Période, format, échéance, champs

Attendu : Générer rapport selon modèle versionné.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-RPT-02 — Agrégation

Référence : Document 07 / RM-RPT-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : EUR + USD : conversion tracée ; contrôler les entrées : Devise, taux daté, périmètre

Attendu : Ne pas sommer des devises différentes sans conversion.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-INT-01 — Réception message

Référence : Document 07 / RM-INT-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Même clé, autre montant : refus ; contrôler les entrées : Système, référence, empreinte

Attendu : Rejeu identique : résultat précédent ; contenu différent : conflit.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-INT-02 — Rapprochement

Référence : Document 07 / RM-INT-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Écart au seuil : résultat explicite ; contrôler les entrées : Tolérance, devise, date

Attendu : Classer écart selon règle.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-01 — Création version

Référence : Document 07 / RM-REG-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Référence manquante : refus ; contrôler les entrées : Référence juridique, motif, périmètre, paramètres

Attendu : Exiger métadonnées et validation de types.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-02 — Soumission

Référence : Document 07 / RM-REG-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Chevauchement incompatible : blocage ; contrôler les entrées : Simulation, empreinte, conflits

Attendu : Figer contenu soumis ; refuser ambiguïté.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-03 — Approbation/rejet

Référence : Document 07 / RM-REG-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : Auto-approbation API : refus ; contrôler les entrées : Maker, Checker, habilitations, empreinte

Attendu : Second utilisateur distinct ; décision motivée et atomique.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-04 — Modification soumise

Référence : Document 07 / RM-REG-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Contenu modifié : ancienne décision invalide ; contrôler les entrées : Révision et empreinte

Attendu : Invalider validation précédente ; nouvelle soumission.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-05 — Activation

Référence : Document 07 / RM-REG-05 | Niveau : unitaire + intégration | Priorité : P0

Actions : Deux activations incompatibles : refus ; contrôler les entrées : Version approuvée, date effet, empreinte

Attendu : Activer seulement version approuvée inchangée ; verrouiller famille.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-06 — Retrait/suspension/réactivation

Référence : Document 07 / RM-REG-06 | Niveau : unitaire + intégration | Priorité : P0

Actions : Retrait sans Checker : refus ; contrôler les entrées : Demande, motif, Checker

Attendu : Même circuit que création ; aucune édition directe.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-07 — Exécution

Référence : Document 07 / RM-REG-07 | Niveau : unitaire + intégration | Priorité : P0

Actions : Rejouer ancien calcul après changement ; contrôler les entrées : Versions, entrées, résultat, moteur

Attendu : Persister preuve reproductible.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-REG-08 — Absence règle requise

Référence : Document 07 / RM-REG-08 | Niveau : unitaire + intégration | Priorité : P0

Actions : Aucune règle applicable : blocage ; contrôler les entrées : Famille, contexte

Attendu : Bloquer sans valeur implicite ; alerter.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-AUD-01 — Toute mutation

Référence : Document 07 / RM-AUD-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Panne audit : aucune mutation ; contrôler les entrées : Acteur, objet, avant/après, motif, corrélation

Attendu : Persister audit dans même transaction ; rollback si échec.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-AUD-02 — Refus, accès sensible, maintenance

Référence : Document 07 / RM-AUD-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : Accès refusé tracé ; contrôler les entrées : Identité, résultat, canal

Attendu : Journaliser séparément les échecs et corréler IAM/infrastructure.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-AUD-03 — Accès journal

Référence : Document 07 / RM-AUD-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : Admin ne peut effacer audit ; contrôler les entrées : Rôle, périmètre, politique conservation

Attendu : Interdire édition/suppression applicative ; tracer export.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-AUD-04 — Réinitialisation POC

Référence : Document 07 / RM-AUD-04 | Niveau : unitaire + intégration | Priorité : P0

Actions : Reset conserve audit ; contrôler les entrées : Ticket, acteur, périmètre

Attendu : Conserver traces ; exclure secrets des valeurs avant/après.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-NOT-01 — Événement réglementaire

Référence : Document 07 / RM-NOT-01 | Niveau : unitaire + intégration | Priorité : P0

Actions : Panne outbox : rollback ; contrôler les entrées : Version, acteur, destinataires, modèle

Attendu : Créer outbox atomiquement pour chaque événement obligatoire.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-NOT-02 — Envoi email

Référence : Document 07 / RM-NOT-02 | Niveau : unitaire + intégration | Priorité : P0

Actions : SMTP indisponible : reprise ; contrôler les entrées : Rôles destinataires, modèle, retries

Attendu : SMTP test, destinataires contrôlés ; suivi des tentatives.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-RM-NOT-03 — Configuration notification

Référence : Document 07 / RM-NOT-03 | Niveau : unitaire + intégration | Priorité : P0

Actions : Désactivation obligatoire refusée ; contrôler les entrées : Politique, modèle, destinataires

Attendu : Ne pas neutraliser événements obligatoires ; audit et double validation si sensible.

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-101 — Liste des dossiers

Référence : Document 09 / UI-101 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /dossiers ; exercer Filtrer, ouvrir, créer

Attendu : Périmètre serveur ; pagination et états vides

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-102 — Création de dossier

Référence : Document 09 / UI-102 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /dossiers/new ; exercer Enregistrer brouillon, annuler

Attendu : Montant exact ; pièces selon règle ; pas de seuil local

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-103 — Détail et chronologie

Référence : Document 09 / UI-103 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /dossiers/:id ; exercer Soumettre, décider si autorisé

Attendu : ETag ; motif ; état serveur ; aucune auto-validation interdite

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-104 — Parties commerciales

Référence : Document 09 / UI-104 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /parties ; exercer Créer, consulter

Attendu : Données synthétiques uniquement

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-110 — Transferts internationaux

Référence : Document 09 / UI-110 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /transfers ; exercer Créer, filtrer, ouvrir

Attendu : Contrôle réglementaire serveur

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-111 — Détail transfert

Référence : Document 09 / UI-111 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /transfers/:id ; exercer Soumettre, décider, demander exécution simulée

Attendu : 202 distinct de confirmation ; pas de double exécution

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-120 — Rapatriements

Référence : Document 09 / UI-120 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /repatriations ; exercer Déclarer encaissement, consulter solde

Attendu : Affectation et résiduel calculés serveur

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-121 — Détail rapatriement

Référence : Document 09 / UI-121 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /repatriations/:id ; exercer Soumettre, décider, initier rétrocession

Attendu : Encaissements partiels visibles ; version réglementaire

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-130 — Rétrocession

Référence : Document 09 / UI-130 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /retrocession ; exercer Créer, consulter calcul

Attendu : Taux non modifiable dans formulaire métier

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-131 — Détail rétrocession

Référence : Document 09 / UI-131 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /retrocession/:id ; exercer Soumettre, décider, demander règlement simulé

Attendu : Pas de paiement réel ; confirmation externe requise

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-140 — Allocation de devises

Référence : Document 09 / UI-140 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /fx-requests ; exercer Créer, consulter

Attendu : Quota et disponibilité évalués serveur

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-141 — Détail allocation

Référence : Document 09 / UI-141 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /fx-requests/:id ; exercer Soumettre, décider, réserver, confirmer selon état

Attendu : Concurrence et disponibilité vérifiées serveur

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-150 — Alertes conformité

Référence : Document 09 / UI-150 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /alerts ; exercer Assigner, résoudre avec justification

Attendu : Résolution ne contourne pas une règle bloquante

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-151 — File de validation

Référence : Document 09 / UI-151 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /tasks ; exercer Ouvrir, décider

Attendu : Décision unique ; vérification personne stable

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-160 — Catalogue réglementaire

Référence : Document 09 / UI-160 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /regulatory/rules ; exercer Créer règle, consulter versions

Attendu : Aucun script libre

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-161 — Éditeur de version

Référence : Document 09 / UI-161 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /regulatory/versions/new ; exercer Créer brouillon, prévisualiser

Attendu : Éditeur déclaratif ; modification brouillon à contractualiser

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-162 — Simulation réglementaire

Référence : Document 09 / UI-162 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /regulatory/versions/:id/simulate ; exercer Simuler, comparer résultats

Attendu : Aucune mutation des opérations ; résultat non décisionnel

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-163 — Validation réglementaire

Référence : Document 09 / UI-163 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /regulatory/versions/:id ; exercer Soumettre, approuver, rejeter, demander retrait

Attendu : Checker distinct ; retrait à approuver ; activation serveur

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-164 — Textes juridiques

Référence : Document 09 / UI-164 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /regulatory/legal-texts ; exercer Créer référence, consulter

Attendu : Sources officielles à valider ; données POC fictives

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-170 — Audit

Référence : Document 09 / UI-170 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /audit ; exercer Filtrer, consulter

Attendu : Lecture seule ; masquage des secrets et données non autorisées

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-171 — Notifications

Référence : Document 09 / UI-171 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /notifications ; exercer Consulter, relancer si habilité

Attendu : Accepté SMTP ne signifie pas livré ; relance auditée

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-172 — Politiques de notification

Référence : Document 09 / UI-172 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /notification-policies ; exercer Créer, soumettre, décider

Attendu : Événements obligatoires non désactivables

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-180 — Référentiels

Référence : Document 09 / UI-180 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /admin/referentials ; exercer Consulter, créer selon droits, valider taux

Attendu : Aucun taux fictif présenté comme officiel

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-181 — Institutions et agences

Référence : Document 09 / UI-181 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /admin/institutions ; exercer Créer, consulter

Attendu : Hiérarchie et périmètre vérifiés

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-182 — Habilitations

Référence : Document 09 / UI-182 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /admin/grants ; exercer Attribuer, révoquer

Attendu : Pas de mot de passe ; administration IAM distincte

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-190 — Documents

Référence : Document 09 / UI-190 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /documents ; exercer Consulter métadonnées, ajouter

Attendu : Upload binaire à contractualiser ; fichiers fictifs

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-191 — Intégrations

Référence : Document 09 / UI-191 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /integration/messages ; exercer Consulter, retraiter

Attendu : Payload masqué ; rejeu idempotent

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-192 — Rapprochements

Référence : Document 09 / UI-192 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /reconciliation-batches ; exercer Lancer, examiner, décider

Attendu : Écart non effacé ; traitement asynchrone

Statut : NOT_RUN. Preuve : à renseigner.

### TEST-UI-193 — Rapports

Référence : Document 09 / UI-193 | Niveau : frontend + E2E | Priorité : À confirmer

Actions : Ouvrir /reports ; exercer Générer, consulter

Attendu : Téléchargement à contractualiser ; périmètre serveur

Statut : NOT_RUN. Preuve : à renseigner.

### API-01 — Préconditions

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : POST sans clé puis If-Match absent/obsolète

Attendu : Erreur contractuelle ; 428/412 pour If-Match

Statut : NOT_RUN. Preuve : à renseigner.

### API-02 — Pagination

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Trier et paginer avec égalités de valeurs

Attendu : Ordre stable, aucune fuite

Statut : NOT_RUN. Preuve : à renseigner.

### API-03 — Erreurs

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Provoquer 422 et 503

Attendu : Problem Details sans secret

Statut : NOT_RUN. Preuve : à renseigner.

### PERF-01 — Charge

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : 20 utilisateurs, 10 000 dossiers, plateau 20 min

Attendu : p95 lectures < 2 s ; intégrité intacte

Statut : NOT_RUN. Preuve : à renseigner.

### OPS-01 — Rollback

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Déployer image précédente après migration compatible

Attendu : Service restauré ; données intactes

Statut : NOT_RUN. Preuve : à renseigner.

### OPS-02 — Outbox crash

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Arrêter worker après acceptation SMTP puis reprendre

Attendu : Aucun doublon métier ; email potentiellement répété

Statut : NOT_RUN. Preuve : à renseigner.

### DB-01 — Migration

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Flyway base vide puis upgrade ; tester contraintes V002

Attendu : Migrations reproductibles et contraintes actives

Statut : NOT_RUN. Preuve : à renseigner.

### DB-02 — Précision

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Avec PostgreSQL réel, tester montant 9999999999999999.99999999 accepté, 10000000000000000 et 0.123456789 refusés avant écriture ; taux 0.000000000001 accepté et 0.0000000000001 refusé ; écart -0.00000001 conservé ; vérifier l'aller-retour API → BigDecimal → PostgreSQL → API et les calculs avec arrondi versionné.

Attendu : Valeurs relues exactes ; entrées hors contrat refusées par l'API avec 400 INVALID_DECIMAL, sans mutation, audit de succès ni outbox ; aucun arrondi implicite.

Statut : NOT_RUN. Preuve : à renseigner.

### ARCH-01 — Frontières

Référence : Documents 02, 06, 08, 11 | Niveau : technique | Priorité : P0

Actions : Exécuter vérification Modulith et ArchUnit

Attendu : Aucune dépendance interdite

Statut : NOT_RUN. Preuve : à renseigner.

## 13. Modèle de procès-verbal

Version Git / digest image ; date UTC ; environnement ; responsable ; nombre applicable/exécuté/réussi/échoué/bloqué ; anomalies ; résultats sécurité et restauration ; décisions et réserves ; signatures propriétaire produit, technique et sécurité. Aucun résultat prérempli.
