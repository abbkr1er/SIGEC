# État de développement SIGEC

## SIG-022 — Simulation et notifications réglementaires

- Date : 2026-12-31
- Branche : `feat/SIG-022-simulation-notifications`, basée sur le commit local SIG-021 `c52aacd` ; aucun push
- Ticket / statut : SIG-022 / REVIEW (noyau de simulation et destinataires réglementaires testés ; API, interface, CI et recettes de bout en bout encore requises)
- Dépendances : SIG-011 et SIG-021 disponibles localement
- Fichiers modifiés : V011, `DeclarativeRuleCalculator`, `RegulatorySimulationService`, `JdbcRegulatoryRecipientPlan`, tests unitaires et PostgreSQL/Mailpit, documentation réglementaire, notification et base, ce journal
- Décisions : simulation de deux versions de la même règle sur des faits fictifs identiques ; aucune mutation des exécutions historiques ; refus de calcul non exact ou hors capacité ; simulation `PASS` liée à l'empreinte du brouillon et auditée atomiquement ; destinataires SMTP issus des politiques, rôles, habilitations et portées actifs ; adresses de test `example.test` ; échec de la transition sans destinataire ; SMTP après commit avec reprise par outbox
- Commandes et résultats : test unitaire du calculateur : 3 tests réussis ; test intégré SIG-022 : PostgreSQL 18.7 et Mailpit v1.27.5 jetables, V001–V010 puis V011 appliquées et validées, un test réussi, y compris 70/80 fictif, historique inchangé, simulation bloquée, isolation des destinataires, soumission/approbation/activation/rejet, panne et reprise SMTP ; `mvn -o -q verify` avec JDK 21 et dépôt local : code 0, 40 tests normaux, zéro échec ; test intégré relancé après le scénario de rejet : code 0 ; `git diff --check` : code 0
- Tests non exécutés : T15/T16 via interface et API, CI distante, revue humaine, révocation IAM concurrente et annuaire opérationnel
- Limites : aucune route de simulation ou administration n'est ouverte ; les faits fictifs doivent être garantis par le futur adaptateur. Les tables génériques de notification interne ne sont pas alimentées par ce parcours ; `notify.outbox` porte la preuve SMTP. Le planificateur d'activation durable et la coordination IAM/transaction réglementaire restent nécessaires avant mise en service. L'acceptation Mailpit n'atteste pas la lecture du courriel
- Prochaine action : revue et CI de SIG-022, puis ticket suivant du backlog. Aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire

## SIG-021 — Cycle Maker-Checker réglementaire

- Date : 2026-12-31
- Branche : `feat/SIG-021-cycle-maker-checker`, basée sur le commit local SIG-020 `5af2786` ; aucun push
- Ticket / statut : SIG-021 / REVIEW (noyau transactionnel et protections SQL testés ; API, scheduler durable, politique de destinataires, T14/T15 et CI encore requis)
- Dépendances : SIG-010, SIG-015, SIG-019 et SIG-020 disponibles localement
- Fichiers modifiés : V010, `RegulatoryChangeService`, `RegulatoryFingerprint`, test PostgreSQL du cycle, test SIG-020 borné à V009, documentation réglementaire, README base et ce journal
- Décisions : le service opère sur une demande brouillon déjà créée ; soumission fige l'empreinte calculée aussi en base et exige une simulation correspondante ; Maker et Checker sont distincts par `person_id` sous verrou ; approbation/rejet motivés ; activation au fuseau explicite et unique ; portée et conflit contrôlés ; audit avant/après et outbox obligatoires dans chaque transaction ; rôle SQL réglementaire séparé
- Commandes et résultats : test SIG-021 ciblé avec JDK 21, Maven 3.9.12, dépôt hors ligne et PostgreSQL 18.7 jetable : code 0, un test intégrant les transitions, rôles limités, deux approbations concurrentes, refus d'auto-approbation, immutabilité, rejet, idempotence et rollback d'outbox ; V001–V009 puis V010 appliquées et validées. `mvn -o -q verify` : code 0, 36 tests normaux, zéro échec. Après restriction de la date de publication juridique à la date connue et de la visibilité de l'activation, test SIG-021 ciblé relancé : code 0, un test réussi ; `git diff --check` : code 0
- Tests non exécutés : T14/T15 de bout en bout, SMTP réel, retrait/suspension, création de brouillon et simulation par API, scheduler durable, révocation IAM concurrente, CI distante et revue humaine
- Limites : aucune route d'administration n'est ouverte ; `sigec_regulatory_service` reste NOLOGIN sans compte de connexion. Les destinataires sont fournis par une interface serveur qui doit être reliée à SIG-022 avant mise en service. Le retrait d'une version active reste bloqué. Les anciennes versions sans fuseau d'effet explicite ne peuvent pas être soumises. Les habilitations IAM sont lues sur une connexion dédiée avant la transaction et devront être coordonnées avec elle à l'intégration
- Prochaine action : revue et CI de SIG-021, puis SIG-022 pour simulation, destinataires et notifications. Aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire

## SIG-020 — Résolution temporelle

- Date : 2026-12-31
- Branche : `feat/SIG-020-resolution-temporelle`, basée sur le commit local SIG-019 `336f827` ; aucun push
- Ticket / statut : SIG-020 / REVIEW (résolveur, lecture JDBC et migration testés ; revue humaine, CI et intégration transactionnelle métier encore requises)
- Dépendance : SIG-019 disponible localement
- Fichiers modifiés : V009, `RuleVersionResolver`, `JdbcRuleVersionCatalog`, exception et tests, adaptation du test SIG-017 pour borner Flyway à V008, `docs/regulatory/SIG-020.md`, `sigec-database/README.md`, ce journal
- Décisions : date métier choisie selon `reference_date_kind` approuvé, sans défaut pour les anciennes lignes ; instant de connaissance distinct ; approbation et activation avec empreinte concordante ; période `[début, fin)` ; portées explicites ; priorité numérique la plus grande, égalité et absence bloquantes ; aucune hiérarchie déduite de la géographie
- Commandes et résultats : tests ciblés avec JDK 21, Maven 3.9.12, dépôt local hors ligne et PostgreSQL 18.7 jetable : code 0, sept tests réussis ; V001–V008 appliquées puis V009 sur base existante, `flyway validate` réussi. Première suite complète : échec d'une assertion SIG-017 qui comptait V008 et V009 ensemble ; test borné à V008 comme prévu par son périmètre. Seconde suite `mvn -o -q verify` : code 0, 35 tests normaux, zéro échec. Après ajout du refus d'une activation antérieure à son approbation, test PostgreSQL ciblé relancé : code 0, un test réussi ; `git diff --check` : code 0
- Tests non exécutés : T16 via interface, concurrence réelle activation/décision métier, cumul des contrôles indépendants, revue humaine et CI distante
- Limites : le rôle `sigec_runtime` n'a pas de lecture réglementaire ; le lecteur attend une connexion autorisée de SIG-021. Le mode de cumul des contrôles indépendants n'est pas encore modélisé : une égalité bloque par prudence. Le futur service métier doit revalider le choix avant commit et conserver l'ID de version. Les anciennes versions sans type de date métier bloquent tant qu'elles ne sont pas examinées
- Prochaine action : revue et CI de SIG-020, puis SIG-021 (cycle Maker-Checker et intégration du lecteur). Aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire

## SIG-019 — Modèle déclaratif typé

- Date : 2026-12-31
- Branche : `feat/SIG-019-modele-declaratif`, basée sur le commit local SIG-018 `3530e6e` ; aucun push
- Ticket / statut : SIG-019 / REVIEW (validateur et tests unitaires terminés ; revue humaine, CI et intégration au cycle réglementaire encore requises)
- Dépendances : SIG-007 et SIG-017 disponibles localement
- Fichiers modifiés : `RuleDefinitionValidator`, exception et tests, `docs/regulatory/SIG-019.md`, ce journal
- Décisions : JSON de version 1 à champs stricts ; faits et devises fournis côté serveur ; types, unités, références et arités contrôlés ; formules et exemptions bornées ; détection des contradictions simples ; aucune exécution de script, mutation ou valeur réglementaire codée
- Commandes et résultats : test ciblé `RuleDefinitionValidatorTest` avec JDK 21, Maven 3.9.12 et dépôt local hors ligne : code 0, cinq tests réussis ; `mvn -o -q verify` avec Docker Desktop et PostgreSQL 18.7 jetable : code 0, 28 tests normaux, zéro échec ; après un resserrement des types de `MUL`/`DIV`, test ciblé relancé : code 0, cinq tests réussis ; `git diff --check` : code 0
- Tests non exécutés : T16 via interface, ST18 de bout en bout, revue humaine, CI distante, simulation et activation de version
- Limites : pas encore de service d'écriture réglementaire ni de moteur d'évaluation ; le futur moteur devra contrôler son temps et son nombre d'opérations en exécution. L'analyse des contradictions reste partielle pour `OR`, `NOT` et les expressions calculées. La résolution temporelle et de portée relève de SIG-020 ; Maker-Checker et audit de SIG-021. Aucune règle n'est activée par ce ticket
- Prochaine action : revue et CI de SIG-019, puis SIG-020. Aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire

## SIG-018 — Institutions et comptes fictifs

- Date : 2026-12-31
- Branche : `feat/SIG-018-identites-fictives`, basée sur le commit local SIG-017 `edf6f96` ; aucun push
- Ticket / statut : SIG-018 / REVIEW (provisionnement local et tests terminés ; revue humaine, CI distante et enrôlement TOTP interactif encore requis)
- Dépendances : SIG-014 et SIG-017 disponibles localement
- Fichiers modifiés : chargeur Keycloak Node, script PowerShell de démonstration, accès PostgreSQL temporaire sur boucle locale, bootstrap Flyway ciblé, tests des fixtures/MFA, job CI, documentation et ce journal. Les secrets et mappings générés restent sous `.secrets/`, hors Git.
- Décisions : 36 subjects OIDC réels du realm local sont associés aux 36 `personId` stables du kit dans `sigec_demo`. Chaque nouveau compte a un mot de passe temporaire aléatoire distinct et exige `UPDATE_PASSWORD` puis `CONFIGURE_TOTP`. Aucun rôle du JSON ne crée de droit métier implicite : zéro habilitation active. `sigec_demo` est distinct de la base métier `sigec`. Le port PostgreSQL local n'est ouvert que pendant Flyway et le chargement.
- Commandes et résultats : premier provisionnement Keycloak : 36 comptes créés ; réexécution : 36 vérifiés, zéro création. `provision-demo-local.ps1` code 0, Flyway V001–V008 validées, six pays, douze banques, 36 personnes, 36 comptes et zéro habilitation après réexécutions ; 36 fichiers de mots de passe, 36 empreintes distinctes. ACL de `.secrets/` et des 38 fichiers générés : aucun droit de lecture `CodexSandboxUsers` ; port PostgreSQL refermé (`5432/tcp` sans liaison hôte). `node --test sigec-tests/identity-fixture.test.mjs` : deux tests réussis. `mvn -o -q verify` avec JDK 21, Maven 3.9.12 et Docker Desktop : code 0, 23 tests normaux, zéro échec ; test ciblé `LocalDemoBootstrap` réussi séparément. `git diff --check` code 0.
- Tests non exécutés : CI distante, revue humaine, connexion navigateur avec changement du mot de passe et enrôlement TOTP, T01 HTTP et habilitations métier.
- Limites : les comptes provisionnés ne disposent volontairement d'aucune permission API. Le chargement initial est une fixture locale, pas un service de mutation IAM audité ; les modifications futures devront suivre une politique explicite avec audit. Aucune preuve de MFA effectivement enrôlé ni de connexion utilisateur n'est revendiquée. Les identités restent exclusivement fictives et locales.
- Prochaine action : revue et CI de SIG-018, puis SIG-019 ; planifier l'attribution auditée des habilitations avant les parcours métier. Aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-017 — Pays, devises, taux et calendriers

- Date : 2026-12-31
- Branche : `feat/SIG-017-referentiels`, basée sur le commit local SIG-016 `6d665c3` ; aucun push
- Ticket / statut : SIG-017 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI distante requises)
- Dépendance : SIG-007 disponible localement
- Fichiers modifiés : migration V008, lecteur de taux et calendrier, test de fixtures PostgreSQL, documentation et ce journal ; tests SIG-015/016 bornés à V007
- Décisions : `seed_reference.sql` reste limité aux bases de démonstration et test ; six pays et trois devises sont chargés de façon répétable. Un seul taux actif par paire dirigée et date exacte ; pas d'inversion ni de prolongement implicites. Le lecteur emploie `BigDecimal` et exige une version de calendrier par UUID avec chaque jour explicitement défini, sans présumer de jours fériés officiels ou de convention de report.
- Commandes et résultats : test ciblé SIG-017 code 0 ; V007 puis V008 appliquées et validées sur PostgreSQL 18.7 jetable ; `mvn -o -q verify` avec JDK 21, Maven 3.9.12 et Docker Desktop : code 0, 23 tests, zéro échec. Test : six pays, trois devises et douze banques fictives après double chargement, taux à date exacte et précision 12 décimales, doublon actif refusé, deux versions de calendrier et dates absentes refusées ; `git diff --check` code 0.
- Tests non exécutés : revue humaine, CI distante, API de consultation/administration et parcours métier exploitant les taux et calendriers.
- Limites : aucun taux réglementaire officiel ou jour férié officiel n'est chargé ; les taux et jours de test sont synthétiques. Aucun endpoint d'écriture ni chargement de taux/calendriers en production. Les futures mutations doivent intégrer audit, habilitations et, selon le cas, Maker-Checker et outbox.
- Prochaine action : revue et CI de SIG-017, puis SIG-018 (institutions et comptes fictifs) ; aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-016 — Tests accès croisé

- Date : 2026-12-31
- Branche : `feat/SIG-016-acces-croise`, basée sur le commit local SIG-015 `b7b9269` ; aucun push
- Ticket / statut : SIG-016 / BLOCKED pour acceptation (tests locaux IAM/RLS réalisés ; routes HTTP métier absentes et CI distante non exécutée)
- Dépendances : SIG-014 et SIG-015 disponibles localement
- Fichiers modifiés : test PostgreSQL `CrossInstitutionAccessTest`, assertions IAM pour `READ`/`EXPORT`/`UPDATE`, résumé de preuve CI, documentation et ce journal
- Décisions : tester avec deux banques d'un même pays sous le rôle non propriétaire `sigec_runtime`, y compris `COPY` CSV et connexion réutilisée. Le test SQL est distingué de la recette HTTP ST02/T01 ; aucune route fictive n'est introduite pour simuler cette recette.
- Commandes et résultats : test ciblé SIG-016 code 0 ; `mvn -o -q verify` avec JDK 21, Maven 3.9.12 et Docker Desktop : code 0, 22 tests, zéro échec. V001–V007 appliquées et validées sur PostgreSQL 18.7 jetable. Liste, page, détail par ID, CSV, document et mutations refusent les données de l'autre banque ; sans contexte aucune ligne, changement de contexte sans fuite ; `git diff --check` code 0. Le rapport local `CrossInstitutionAccessTest` indique 1 test, zéro échec.
- Tests non exécutés : CI distante, revue humaine, HTTP 404/403 par objet, exports applicatifs, téléchargement de fichiers et T01/ST02 de bout en bout.
- Limites : aucun endpoint métier correspondant n'existe ; l'acceptation complète de SIG-016 exige ces routes, leur contrôle d'objet et les tests HTTP associés. Les portées pays sur plusieurs banques nécessitent un contexte RLS transactionnel adapté.
- Prochaine action : ouvrir les tickets métier qui ajoutent ces routes, puis reprendre ST02/T01 et la CI distante ; SIG-017 peut avancer indépendamment. Aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-015 — Séparation des tâches

- Date : 2026-12-31
- Branche : `feat/SIG-015-separation-taches`, basée sur le commit local SIG-014 `bf99254` ; aucun push
- Ticket / statut : SIG-015 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI distante requises)
- Dépendance : SIG-014 disponible localement
- Fichiers modifiés : migration V007, contrôle d'approbation dans le lecteur IAM, tests PostgreSQL et documentation ; test SIG-014 borné à V006
- Décisions : l'approbation exige la permission explicite `APPROVE` sur `reg.change_request` ; `ADMIN` n'a pas de passe-droit. L'auteur est lu depuis la demande soumise en base et comparé au `person_id` du Checker vérifié. V007 limite la lecture réglementaire du rôle IAM à trois colonnes et rend `maker_id` immuable ; le trigger de décision V001 reste la défense en base.
- Commandes et résultats : `mvn -o -q verify` avec JDK 21, Maven 3.9.12 et Docker Desktop : code 0, 21 tests, zéro échec. V006 puis V007 appliquées et validées sur PostgreSQL 18.7 jetable ; second compte de la même personne et `ADMIN` technique refusés, tiers habilité accepté, insertion SQL directe du Maker refusée, substitution de Maker refusée, lecteur IAM sans insertion de décision ; `git diff --check` code 0.
- Tests non exécutés : revue humaine, CI distante et T14 de bout en bout avec soumission, approbation HTTP, activation, audit et outbox. Aucun endpoint réglementaire de décision n'est ouvert par SIG-015.
- Limites : le futur service SIG-021 doit intégrer le contrôle dans sa transaction, fixer le `checker_id` depuis l'identité vérifiée, vérifier le périmètre réglementaire et assurer l'audit et l'outbox atomiques. Le contrôle seul ne constitue pas le cycle réglementaire complet.
- Prochaine action : revue et CI de SIG-015, puis SIG-016 (accès croisé) ; aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-014 — Identité et permissions

- Date : 2026-12-31
- Branche : `feat/SIG-014-identite-permissions`, basée sur le commit local SIG-013 `666db86` ; aucun push
- Ticket / statut : SIG-014 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI distante encore requises par la Definition of Done du document 14)
- Dépendances : SIG-008 et SIG-013 disponibles localement
- Fichiers modifiés : migration V006, lecteur IAM et contrôleur de capacités, contrôle JWT/API, raccordement du shell Angular et proxy de développement, tests PostgreSQL/HTTP, contrat OpenAPI, documentation et ce journal ; test SMTP existant ciblé sur V005
- Décisions : `person_id` stable distinct des comptes OIDC ; aucun rôle ou périmètre tiré du JWT ou d'un en-tête client. Chaque requête `/api/**` relit les statuts et dates du compte, de la personne, du rôle, de l'habilitation et des permissions dans PostgreSQL ; aucun lecteur IAM configuré signifie refus. V006 crée un rôle de lecture IAM distinct du runtime bancaire, sans compte de connexion ni secret versionné. Périmètres `INSTITUTION` et `COUNTRY` seulement ; plusieurs périmètres actifs sont refusés jusqu'à une sélection sûre. Les permissions `OPEN` sur `ui.section.*` alimentent le shell, tandis que les futurs endpoints métier devront vérifier chaque objet via `permitsInstitution` et RLS.
- Commandes et résultats : V005 puis V006 appliquées et validées sur PostgreSQL 18.7 jetable ; `mvn -o -q verify` avec JDK 21, Maven 3.9.12 et Docker Desktop : code 0, 20 tests, zéro échec. Tests ciblés : deux comptes liés à une même personne, banque voisine du même pays refusée, portée pays limitée aux institutions actives de ce pays, compte/personne/rôle/habilitation/permission révoqués refusés, multi-périmètre refusé, lecteur IAM sans écriture et runtime bancaire sans lecture IAM ; HTTP avec JWT signé et capacités sans cache, révocation appliquée à la requête suivante. Node 24.24.0 : 6 tests frontend réussis et build Angular code 0 ; contrat `identity.openapi.yaml` chargé par SnakeYAML 2.7 ; `git diff --check` code 0. Un premier `verify` a échoué parce que le test SIG-011 comptait V006 en plus de V005 ; sa cible a été bornée à V005 et la suite complète a ensuite réussi.
- Tests non exécutés : revue humaine, CI distante, connexion interactive Keycloak/MFA avec comptes provisionnés, parcours navigateur complet, T01 sur listes/identifiants métier, export et documents, test de charge et sélection de plusieurs périmètres.
- Limites : aucun compte IAM de démonstration ni login PostgreSQL de lecture n'est créé dans Git ; le backend attend une connexion IAM en lecture seule fournie hors dépôt. Les portées régionales multi-pays et mandats nécessitent un modèle explicite. Le shell n'affiche des sections qu'après provisionnement réel ; aucune route métier n'est ouverte. Les contrôles d'objet des futurs endpoints sont à intégrer et à tester dans SIG-016.
- Prochaine action : revue et CI de SIG-014, puis SIG-015 (séparation des tâches) et SIG-016 (accès croisé) ; aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-013 — Keycloak OIDC

- Date : 2026-12-31
- Branche : `feat/SIG-013-keycloak-oidc`, basée sur le commit local SIG-012 `5589236` ; aucun push
- Ticket / statut : SIG-013 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI distante encore requises par la Definition of Done du document 14)
- Dépendance : SIG-005 validé ; Keycloak 26.8.4 et ses services de base sains sur le poste local
- Fichiers modifiés : import du realm et profil Compose OIDC local, configuration et test Spring Security, flux OIDC Angular et tests, documentation IAM/infrastructure/frontend, CI frontend et ce journal
- Décisions : realm `sigec-poc` sans compte ni secret versionné ; client Angular public en Code Flow avec PKCE S256, redirection locale exacte, implicit et direct grant désactivés ; formulaire mot de passe puis OTP tous deux requis et enrôlement TOTP par défaut ; access token cinq minutes, inactivité quinze minutes, session maximale huit heures. Le navigateur ne conserve que le vérificateur PKCE, `state` et `nonce` temporairement dans `sessionStorage` ; jetons uniquement en mémoire et effacés à expiration/déconnexion ; aucun refresh silencieux. L'API stateless exige un access token RS256 pour `/api/**` et vérifie JWKS, issuer exact, audience `sigec-api`, expiration et `nbf`. Les droits métier et le périmètre restent refusés tant que SIG-014 n'a pas fourni les capacités serveur.
- Commandes et résultats : téléchargement Maven Spring Security autorisé ; `docker compose -f compose.yaml -f compose.oidc-local.yaml up -d --wait --pull never keycloak` : Keycloak sain, realm importé ; découverte OIDC : issuer local exact ; administration Keycloak : flux mot de passe/OTP `REQUIRED`, `CONFIGURE_TOTP` par défaut, client public, PKCE S256 et mapper audience présents. `mvn -o -q verify` avec JDK 21, Maven 3.9.12 et Docker Desktop : code 0, 18 tests réussis dont HTTP JWT valide et refus absent, malformé, mauvaise signature, issuer/audience erronés, expiré et prématuré ; build Angular avec Node 24.24.0 : code 0 ; test frontend : 6 tests réussis (navigation, parité FR/EN, PKCE, claims et état du callback).
- Tests non exécutés : revue humaine, CI distante, essai navigateur interactif avec un utilisateur TOTP, révocation et rotation JWKS, parcours de réauthentification et E2E. Une tentative de contrôle HTTP de la page d'autorisation PKCE a expiré sans résultat exploitable ; la configuration PKCE effective a été lue via l'API d'administration Keycloak.
- Limites : l'import du realm ne modifie pas un realm existant ; le profil Compose OIDC publie Keycloak sur `127.0.0.1:8080` pour essais locaux seulement, tandis que le Compose de base garde ses ports privés. Le frontend affiche encore l'état sans habilitations après retour OIDC, car l'association personne/compte et les capacités serveur sont prévues par SIG-014. Les URL HTTPS, origines et redirections de déploiement restent à définir avant toute exposition.
- Prochaine action : revue et CI de SIG-013, puis SIG-014 (identité et permissions) ; aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-012 — Shell Angular

- Date : 2026-12-31
- Branche : `feat/SIG-012-shell-angular`, basée sur le commit local SIG-011 `d7c6f7c` ; aucun push
- Ticket / statut : SIG-012 / REVIEW (shell et tests locaux terminés ; revue humaine et CI encore requises par la Definition of Done du document 14)
- Dépendances : SIG-003 et SIG-006 disponibles localement
- Fichiers modifiés : shell, navigation, routes, états communs et traductions du frontend, tests de navigation, job frontend CI, documentation de l'interface et ce journal
- Décisions : bandeau « Démonstration — données fictives » permanent ; quatre espaces de travail ; menu et gardes de routes calculés par intersection du profil affiché et des sections autorisées par une source de session fiable ; un profil seul ne donne aucun accès. Sans source de session raccordée, chargement puis erreur avec nouvel essai, sans navigation de section. Les routes métier restent des emplacements vides ; la source de session et la déconnexion réelles relèvent des tickets IAM. Les autorisations effectives resteront contrôlées par le serveur.
- Commandes et résultats : Angular CLI 22.3.2 lancé directement avec Node 24.24.0 : build réussi, bundle généré ; `node --experimental-strip-types --test tests/navigation.test.mjs` : 3 tests réussis (aucun droit par profil seul, intersection profil/capacités, parité FR/EN). Le job CI frontend exécute désormais `npm run test:shell` avant le build.
- Tests non exécutés : CI distante, revue humaine, contrôle visuel dans le navigateur, parcours OIDC, intégration de capacités réelles et tests E2E. Le navigateur intégré n'a pas pu joindre le serveur local sur `127.0.0.1:4200` (délai d'attente).
- Limites : aucune API d'identité/capacités ni session OIDC n'est encore définie ou raccordée ; le shell affiche donc l'état d'erreur en exécution normale. Les garde-routes sont une aide d'interface et ne protègent pas les ressources serveur. Le contenu métier et les permissions côté serveur relèvent de tickets ultérieurs.
- Prochaine action : revue et CI de SIG-012, puis SIG-013 (Keycloak OIDC) selon le backlog ; aucun push sans accord. Une nouvelle session de conversation n'est pas nécessaire.

## SIG-011 — Outbox et SMTP

- Date : 2026-12-31
- Branche : `feat/SIG-011-outbox-smtp`, basée sur le commit local SIG-010 `d89dd92` ; aucun push
- Ticket / statut : SIG-011 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI encore requises par la Definition of Done du document 14)
- Dépendance : SIG-010 disponible localement
- Fichiers modifiés : migration V005, `SmtpOutboxWriter`, `SmtpOutboxDispatcher`, `MailpitSmtpGateway`, erreur HTTP et tests, `docs/notification/README.md`, documentation DB/contrats et ce journal ; tests antérieurs ciblés sur V004
- Décisions : `notify.outbox` porte l'institution, le destinataire de test, le message et l'état SMTP ; rôle worker NOLOGIN séparé du runtime bancaire, audit worker limité aux objets SMTP de leur institution ; insertion dans la transaction mutation/audit/idempotence ; `FOR UPDATE SKIP LOCKED`, bail à jeton, compteur et retry borné ; chaque changement d'état worker est audité atomiquement ; `ACCEPTED_SMTP` distinct de livraison réelle ; `ALERT` et horodatage durables après échec terminal. Seules les adresses `example.test` et Mailpit ou boucle locale sont autorisées par le code SMTP
- Commandes et résultats : `mvn -o verify` avec JDK 21, Maven 3.9.12, Docker Desktop, PostgreSQL 18.7 et Mailpit v1.27.5 : BUILD SUCCESS, 17 tests, zéro échec ; test ciblé `SmtpOutboxIntegrationTest` relancé après ajout de l'audit worker, BUILD SUCCESS. V005 appliquée et validée sur V004 contenant déjà un dossier et une ancienne ligne d'outbox sans périmètre ; cette ligne reste conservée et n'est pas envoyée ; insertion runtime sans destinataire refusée ; panne d'insertion outbox annule mutation, audit et clé ; panne d'audit worker annule la prise de bail ; panne SMTP après commit laisse la décision, puis reprise vers Mailpit confirmée par son API ; deux workers ne réclament pas simultanément la même ligne ; deux échecs conduisent à `ALERT` sans troisième essai ; HTTP 503 générique vérifié
- Tests non exécutés : revue humaine, CI distante, recette E2E T15, routage réel des destinataires et modèles réglementaires, reprise manuelle auditée, planification du worker dans l'application et supervision active des alertes
- Limites : l'alerte est durable en base mais son branchement à la supervision reste à faire ; un crash après acceptation SMTP peut produire un doublon de courriel avec le même `Message-ID`, sans rejouer la commande métier. Les futurs adaptateurs doivent fournir uniquement des contenus minimaux et des destinataires habilités ; aucune route métier n'est ouverte
- Prochaine action : revue et CI de SIG-011, puis SIG-012 (shell Angular) selon le backlog ; aucun push sans accord

## SIG-010 — Audit transactionnel

- Date : 2026-12-31
- Branche : `feat/SIG-010-audit-transactionnel`, basée sur le commit local SIG-009 `98fec10` ; aucun push
- Ticket / statut : SIG-010 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI encore requises par la Definition of Done du document 14)
- Dépendances : SIG-007 et SIG-009 disponibles localement
- Fichiers modifiés : `AuditedCommandAction`, `AuditUnavailableException`, mapping HTTP et tests, `docs/audit/README.md`, `docs/contracts/README.md`, ce journal ; aucune nouvelle migration
- Décisions : l'action auditée écrit l'événement et les détails avant/après sur la connexion du runner idempotent ; l'échec d'audit devient `503 AUDIT_UNAVAILABLE` sans message SQL et annule mutation et clé. Les protections append-only de V001/V002 et le périmètre RLS de V003 restent en vigueur. Le composant exige des détails de changement pour toute mutation réussie ; les projections masquées et les motifs sensibles sont la responsabilité des futurs adaptateurs métier
- Commandes et résultats : `mvn -o verify` avec JDK 21, Maven 3.9.12, dépôt local et Docker Desktop : BUILD SUCCESS, 15 tests, zéro échec. Testcontainers PostgreSQL 18.7 : audit avant/après et identité vérifiés ; droit d'insertion du détail retiré temporairement : mutation, événement et clé d'idempotence absents après rollback, puis même clé réussit après rétablissement ; UPDATE/DELETE/TRUNCATE interdits au runtime, UPDATE refusé au propriétaire par trigger ; HTTP 503 et détail générique vérifiés. Un premier `verify` a échoué parce que Docker Desktop était arrêté ; après démarrage local, les deux exécutions complètes suivantes ont réussi (14 puis 15 tests)
- Tests non exécutés : revue humaine, CI distante, E2E T13, intégration avec routes métier et IAM, journal séparé des refus, ancrage indépendant et reset audité
- Limites : les valeurs avant/après fournies par les futurs adaptateurs doivent être sélectionnées et masquées selon une liste autorisée ; aucun contrôle générique ne peut deviner la sensibilité d'un champ. Aucune route métier n'est ouverte et les événements IAM/OS externes ne sont pas atomiques avec la base métier
- Prochaine action : revue et CI de SIG-010, puis SIG-011 (outbox et SMTP de test), sans push tant que non autorisé

## SIG-009 — Transactions et concurrence

- Date : 2026-12-30
- Branche : `feat/SIG-009-transactions`, basée sur le commit local SIG-008 `8c2e2f9` ; aucun push
- Ticket / statut : SIG-009 / REVIEW (implémentation et tests locaux terminés ; revue humaine et CI encore requises par la Definition of Done du document 14)
- Dépendance : SIG-007 et isolation SIG-008 disponibles localement
- Fichiers modifiés : migration V004, `IdempotentCommandRunner`, exceptions et mapping HTTP 409/412, tests de concurrence et contrat, `sigec-database/README.md`, ce journal
- Décisions : clé unique par client authentifié, institution vérifiée, méthode, cible et clé de requête ; empreinte SHA-256 de la méthode, cible et du corps canonique ; réservation, mutation et résultat dans une transaction ; contrôle des droits avant réservation et avant rejeu ; résultat persistant avec statut, JSON, `Location` et `ETag` ; version optimiste via mise à jour conditionnelle sur `lock_version`. Une réservation inachevée ne peut pas être validée ; un résultat validé ne peut pas être modifié
- Commandes et résultats : Maven 3.9.12, JDK 21, dépôt local hors ligne et Docker Desktop : `mvn -o verify` BUILD SUCCESS, 13 tests, zéro échec ; test ciblé relancé après assertion supplémentaire de refus d'autorisation sur rejeu, BUILD SUCCESS. Testcontainers PostgreSQL 18.7 : V001–V003 appliquées, données fictives insérées, V004 appliquée sur cette base existante et `flyway validate` réussi ; deux commandes simultanées avec la même clé donnent un seul changement de version et un seul audit, même résultat avec `Location`/`ETag` ; conflit de contenu, version périmée, rollback sur erreur d'audit, refus de validation d'une réservation incomplète et immutabilité du résultat vérifiés ; erreurs HTTP 409/412 vérifiées
- Tests non exécutés : revue humaine, CI distante, routes métier réelles avec OIDC/If-Match, outbox et SMTP, E2E et horizon de conservation des clés
- Limites : le test utilise une autorisation synthétique ; l'adaptateur futur devra vérifier identité, droits et institution côté serveur, exiger `Idempotency-Key` et `If-Match`, canoniser le corps JSON et écrire audit/outbox sur la connexion de commande. Aucune route métier n'est ouverte et aucune règle de conservation des clés n'est encore définie
- Prochaine action : revue et CI de SIG-009, puis SIG-010 (audit transactionnel) ; conserver les commits locaux sans push tant que non autorisé

## SIG-008 — Isolation physique

- Date : 2026-12-30
- Branche : `feat/SIG-008-isolation`, basée sur le commit local SIG-007 `1abb448` ; aucun push
- Ticket / statut : SIG-008 / DONE pour le rôle runtime bancaire (RLS, FK de périmètre et refus interinstitution vérifiés avec un rôle non propriétaire)
- Dépendance : SIG-007 terminé, V001/V002 validées sur PostgreSQL 18.7
- Fichiers modifiés : `sigec-backend/src/main/resources/db/migration/V003__institution_isolation.sql`, `sigec-backend/src/test/java/com/sigec/database/InstitutionIsolationTest.java`, adaptation du test SIG-007 pour cibler V002, `sigec-database/README.md`, ce journal
- Décisions : `security.current_institution_id()` lit un contexte transactionnel `sigec.institution_id` ; RLS sur les tables bancaires opérationnelles et audit ; FK composites pour partie/dossier/transfert ; accès retiré au runtime sur les tables globales ou polymorphes non encore cloisonnées. Aucun privilège BYPASSRLS ni propriété de table pour le rôle runtime
- Commandes et résultats : `mvn -o verify` avec JDK 21 et Docker Desktop : BUILD SUCCESS, 11 tests, zéro échec ; Testcontainers PostgreSQL 18.7 : V001–V003 appliquées et validées. Deux banques fictives : FK croisées refusées (`23503`), lignes étrangères invisibles, écriture sous mauvaise institution refusée (`42501`), absence de contexte = zéro ligne, contexte `SET LOCAL` effacé après commit sur la même connexion ; audit filtré ; inventaire SQL : aucune table lisible par `sigec_runtime` dans les schémas sensibles sans RLS
- Tests non exécutés : autorisation nationale/régionale et IAM applicatif, objets polymorphes, notifications et intégrations, tests E2E ; le runtime n'a pas accès à ces tables en attendant un périmètre vérifiable
- Limites : le contexte doit être posé par le serveur après vérification de l'identité, jamais depuis une valeur client ; le rôle `sigec_runtime` reste NOLOGIN dans les tests. RLS est une défense supplémentaire et ne remplace pas les autorisations de chaque endpoint. Aucune API métier exposée par ce ticket
- Prochaine action : SIG-009 (transactions et concurrence) selon le backlog ; intégrer ensuite le contexte transactionnel dans les adaptateurs applicatifs

## SIG-007 — Migrations Flyway

- Date : 2026-12-30
- Branche : `feat/SIG-007-migrations`, basée sur le commit local SIG-006 `8580c5b` ; aucun push
- Ticket / statut : SIG-007 / DONE (V001 et V002 appliquées et validées sur PostgreSQL 18.7 vierge)
- Dépendances : SIG-002 (ADR-0002 acceptée) et SIG-005 (Compose local validé)
- Fichiers modifiés : `sigec-backend/pom.xml`, `sigec-backend/src/main/resources/db/migration/V001__initial_schema.sql`, `V002__technical_constraints_and_privileges.sql`, `sigec-backend/src/test/java/com/sigec/database/FlywayMigrationTest.java`, `sigec-database/README.md`, ce journal
- Décisions : V001 reprend le SQL de conception du document 06 ; V002 ajoute trois contraintes techniques, protège davantage les preuves contre UPDATE/DELETE/TRUNCATE, crée deux rôles NOLOGIN distincts (`sigec_runtime`, `sigec_audit_reader`) et limite les écritures runtime. Le compte de migration doit disposer de CREATEROLE ; comptes de connexion et secrets restent hors Git
- Commandes et résultats : résolution autorisée de Flyway 12.11.0, pilote PostgreSQL et Testcontainers 2.0.5 ; `mvn -o verify` avec JDK 21 et Docker Desktop : BUILD SUCCESS, 10 tests, zéro échec ; Testcontainers sur PostgreSQL 18.7 : V001 puis V002 exécutées chacune une fois, `flyway validate` réussi, précision `numeric(24,8)` et `numeric(30,12)` vérifiée, contraintes et privilèges contrôlés, INSERT audit autorisé au runtime, UPDATE/TRUNCATE/DDL refusés. Deux premières exécutions du test ont échoué sur des assertions de test (format booléen JDBC puis TRUNCATE bloqué d'abord par une FK) ; assertions corrigées et suite finale verte
- Tests non exécutés : RLS et FK composites de périmètre, DB-02 complet d'aller-retour décimal, Maker-Checker métier, rollback atomique audit/outbox, données de démonstration, restauration et déploiement
- Limites : les rôles sont NOLOGIN et doivent être associés à des comptes provisionnés hors migration ; V002 ne fournit pas encore l'isolation interinstitutionnelle ni les transitions réglementaires contrôlées. Aucune API ne doit être exposée sur ce seul socle. Les services Compose durables n'ont pas été migrés : les tests utilisent exclusivement une base jetable
- Prochaine action : SIG-008 (RLS et FK de périmètre), puis intégration applicative des rôles et migrations selon le backlog

## SIG-006 — Contrats communs

- Date : 2026-12-30
- Branche : `feat/SIG-006-contrats-communs`, basée sur le commit local SIG-005 `7c7e106` ; aucun push
- Ticket / statut : SIG-006 / DONE (contrats communs et tests HTTP/unitaires implémentés)
- Dépendance : SIG-003 validé ; SIG-005 isolé dans un commit local avant ce ticket
- Fichiers modifiés : `sigec-backend/pom.xml`, composants `com.sigec.bootstrap` et `com.sigec.shared`, tests associés, `docs/contracts/README.md`, ce journal
- Décisions : Problem Details RFC 9457 avec code et correlationId ; identifiant client borné et filtré ; pagination à base zéro, taille 1–100, tri autorisé avec critère final `id` ; montant/écart/taux en chaînes décimales validées avant conversion `BigDecimal`, sans arrondi implicite
- Commandes et résultats : Maven 3.9.12 avec JDK 21 et dépôt `.tools/m2`, `mvn verify` après téléchargement autorisé des dépendances Spring Web MVC et validation : BUILD SUCCESS ; `mvn -o verify` : BUILD SUCCESS, 9 tests réussis (5 HTTP, 3 décimaux/pagination, 1 Modulith), zéro échec. La première invocation Maven avec un argument `-D` mal transmis par PowerShell a échoué avant compilation ; commande corrigée ensuite
- Tests non exécutés : contrat OpenAPI complet, contrôle HTTP sur de vrais contrôleurs métier, aller-retour décimal PostgreSQL, autorisation et parcours E2E ; ces chemins dépendent des tickets applicatifs et de SIG-007
- Limites : aucune route métier n'est créée ; les routes de sonde n'existent que dans les tests. Les futurs DTO doivent appeler la validation stricte des décimaux pour refuser les nombres JSON ; les contrôles de devise et l'arrondi versionné restent à ajouter dans les opérations métier
- Prochaine action : traiter SIG-007 (migrations Flyway) et intégrer les contrats communs dans chaque nouveau contrôleur

## SIG-005 — Compose local

- Date : 2026-12-30
- Branche : `feat/SIG-005-compose-local` (commit local, sans push)
- Ticket / statut : SIG-005 / DONE (quatre services privés démarrés avec healthchecks, aucun port publié et aucun secret versionné)
- Dépendance : SIG-003 validé et fusionné dans `main`
- Fichiers modifiés : `compose.yaml`, `.env.example`, `.gitignore`, `sigec-infrastructure/README.md`, `README.md`, ce journal
- Décisions : quatre services privés (PostgreSQL métier, PostgreSQL IAM, Keycloak, Mailpit), réseaux Docker internes, aucun port publié, trois secrets par fichiers locaux ignorés par Git ; images versionnées et épinglées par digest. Digests : PostgreSQL `sha256:6ffe8a1f493d046f17c6ba72238347d9b9c63bf90d1dd385ecee394942eaf8bc`, Keycloak `sha256:d6fa62cdbf02f731d58ecc23d26dc90d3696a7bd839d6452189ad19b454bb165`, Mailpit `sha256:5921fa3c3f0a34eb000a89ac8279d1f9d711e486a9a8fd094f7db5a1920256ab`
- Commandes et résultats : Docker Desktop démarré ; `docker compose pull` : code 0 ; `docker compose config --quiet` : code 0 ; `docker compose up -d --wait --wait-timeout 240 --pull never` : code 0 après épinglage par digest ; `docker compose ps --format json` : `postgres`, `keycloak-db`, `keycloak`, `mailpit` tous `healthy`, tous les `PublishedPort` à zéro ; `psql SELECT current_database()` : `sigec` et `keycloak` ; requêtes HTTP sur le réseau privé : Mailpit API v1.27.5 et découverte OIDC `http://keycloak:8080/realms/master` répondent ; `git check-ignore .secrets/postgres-password` : chemin ignoré ; trois secrets locaux aléatoires de 64 caractères, absents de Git ; `git diff --check` : code 0
- Tests non exécutés : flux OIDC applicatif, envoi SMTP par outbox, migrations Flyway, backend/frontend et tests métier ; composants hors périmètre de ce socle
- Limites : le backend, le frontend, Nginx, les simulateurs, le realm et les migrations ne sont pas encore implémentés ; le Compose fournit seulement les dépendances privées du développement local. Les comptes propriétaires PostgreSQL locaux ne doivent pas être utilisés comme rôles runtime applicatifs ; leur séparation relève de SIG-007. Le hostname HTTP de Keycloak est interne à cette configuration locale, sans publication sur l'hôte
- Prochaine action : SIG-006 (contrats communs), puis SIG-007 (migrations et rôles DB distincts) selon le backlog ; construire les images applicatives, le proxy et les simulateurs dans leurs tickets respectifs

## SIG-004 — Pipeline CI

- Date : 2026-12-30
- Branche : `feat/SIG-004-ci` fusionnée dans `main` par la PR #2 ; clôture documentaire sur `docs/SIG-004-cloture`
- Ticket / statut : SIG-004 / DONE (PR #2 fusionnée, quatre jobs CI verts sur `main`, protection active et test négatif effectué)
- Dépendance : SIG-003 validé, PR #1 fusionnée dans `main` le 2026-12-30
- Fichiers modifiés : `.github/workflows/ci.yml`, `docs/ci/README.md`, `docs/adr/0003-outillage-ci.md`, ce journal
- ADR / décision validée : ADR-0003 accepté le 2026-12-30 par validation humaine explicite ; GitHub Actions avec quatre jobs indépendants, actions par SHA complet et Trivy v0.77.0
- Commandes et résultats : Maven 3.9.12 `-o -B --no-transfer-progress verify` avec dépôt `.tools/m2` : code 0, BUILD SUCCESS, 1 test Modulith réussi ; `npm ci --offline` avec cache `.tools/npm-cache` : 252 paquets installés, 0 vulnérabilité signalée par l'audit en cache ; build Angular direct avec Node 24.24.0 : code 0, bundle généré ; YAML lu par SnakeYAML 2.7, quatre jobs présents ; `git diff --check` : code 0. Premier run GitHub PR #2 : `backend` et `frontend` réussis ; `secrets` et `dependencies` échoués sur HTTP 429 de Maven Central avant résultat de scan. Après préparation du cache Maven dans chaque job Trivy, [run CI #3](https://github.com/abbkr1er/SIGEC/actions/runs/52727871172) : quatre jobs réussis. Après actualisation de la branche depuis `main` (`b4c667b`), GitHub affichait quatre checks réussis sur la PR #2 et une fusion bloquée faute d'approbation, avant l'ajustement de la règle. PR #2 fusionnée dans `main` par `47cd5eb` ; [run CI #12 sur `main`](https://github.com/abbkr1er/SIGEC/actions/runs/52781465729) : quatre jobs réussis.
- Tests non exécutés : tests frontend automatisés, PostgreSQL, Keycloak et E2E ; Docker Desktop sans daemon actif
- Limites : dépôt GitHub public `abbkr1er/SIGEC` ; [règle active de `main`](https://github.com/abbkr1er/SIGEC/settings/rules/30898627) sans contournement, exigeant une PR et les checks `backend`, `frontend`, `secrets`, `dependencies` ; nombre d'approbations fixé temporairement à zéro car le projet n'a qu'un contributeur, à réévaluer lors de l'arrivée d'un autre mainteneur ; sur la [PR de test #3](https://github.com/abbkr1er/SIGEC/pull/3), le [run négatif](https://github.com/abbkr1er/SIGEC/actions/runs/52771128143) a affiché les quatre checks en échec et marqués « Required », avec bouton de fusion désactivé ; l'absence de revue bloquait également cette PR à la date de l'essai ; la PR #3 a été fermée sans fusion ; les avis du cache npm local peuvent être obsolètes
- Prochaine action : démarrer SIG-005 (environnement Compose local) dans une nouvelle session
- Validation humaine : ADR-0003 accepté explicitement le 2026-12-30

## Historique SIG-003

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
