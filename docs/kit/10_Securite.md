# SIGEC — Document 10 : Architecture de sécurité détaillée

Version 1.0 | 26 décembre 2026 | Projet pour validation | POC exclusivement fictif

## 1. Périmètre, responsabilités et référentiels

SEC-001 (P0) — Le propriétaire du produit autorise les accès et les démonstrations ; le responsable technique assure la configuration et les correctifs ; un réviseur indépendant vérifie les preuves de recette. Les rôles institutionnels présentés sont fictifs. Aucun accès aux SI réels, aucune donnée bancaire réelle, aucun transfert de fonds. Afficher cette restriction dans chaque portail. La mise en production nécessite une homologation distincte.

SEC-002 (P0) — Utiliser ISO 27001/27002 pour la gouvernance, OWASP ASVS et API Security Top 10 pour la vérification applicative, CIS pour le durcissement et NIST CSF pour le cycle de gestion du risque. Cible proposée ASVS niveau 2, exigences renforcées à déterminer pour les fonctions critiques. Établir une matrice de conformité versionnée après choix des éditions. Aucun label de conformité acquis.

## 2. Architecture et frontières de confiance

SEC-010 (P0) — Internet → pare-feu cloud → Nginx HTTPS → Angular et API Spring Boot. Keycloak expose uniquement les endpoints OIDC nécessaires ; console administrative via accès privé. PostgreSQL, stockage documentaire, worker SMTP et simulateurs sont sur réseaux internes. Le navigateur ne contacte jamais directement PostgreSQL ni SMTP. Les simulateurs n'ont aucun accès aux SI réels. Le backend contrôle toutes les autorisations, indépendamment des menus Angular.

SEC-011 (P0) — Séparer réseau edge, réseau applicatif et réseau données ; autoriser uniquement les flux nécessaires. Nginx vers API et Keycloak ; API vers PostgreSQL, stockage et IAM ; worker vers SMTP de test ; intégration vers simulateurs autorisés. Les connexions de maintenance passent par SSH restreint ou VPN. Interdire les ports DB, SMTP, métriques et consoles publiques. Restreindre les sorties réseau et protéger contre SSRF.

SEC-012 (P1) — En production, segmenter les zones d'interconnexion, administration, données et sauvegardes ; WAF, bastion, SIEM, IAM institutionnel, PKI, gestionnaire de secrets et haute disponibilité selon politique BEAC. Un Droplet unique ne constitue pas une architecture résiliente.

## 3. Analyse des menaces et traitement du risque

SEC-020 (P0) — Tenir un registre des risques avec actif, menace, scénario, probabilité et impact (1 à 5), contrôle, propriétaire, preuve, risque résiduel et décision. Score initial = probabilité × impact ; seuils proposés 1–5 faible, 6–12 modéré, 13–25 élevé. Ne pas accepter de risque élevé sans décision formelle ; aucun risque critique non traité avant exposition.

R01 — Accès interinstitution : 4×5=20 ; contrôle objet, périmètre serveur, tests croisés ; propriétaire backend. R02 — Auto-approbation : 3×5=15 ; identité personne stable et transaction ; propriétaire gouvernance. R03 — Altération réglementaire : 3×5=15 ; empreinte, immuabilité, double validation. R04 — Vol de session : 4×4=16 ; MFA, PKCE, durée courte, révocation. R05 — Falsification audit : 3×5=15 ; privilèges séparés, ancrage indépendant. R06 — Injection : 3×5=15 ; validation et requêtes paramétrées. R07 — Rejeu financier : 4×5=20 ; idempotence et verrouillage. R08 — Fuite de documents : 3×5=15 ; stockage privé, autorisation, quarantaine. R09 — Compromission de dépendance : 3×5=15 ; SBOM, scans, versions épinglées. R10 — Perte du Droplet : 3×4=12 ; sauvegarde hors site et restauration. R11 — Panne SMTP : 4×3=12 ; outbox et alerte interne. R12 — Abus administrateur : 3×5=15 ; séparation des rôles, journal externe. Scores indicatifs avant contrôles ; résiduels à mesurer, non présumés faibles.

## 4. Identité, authentification et sessions

SEC-030 (P0) — Realm sigec-poc ; client Angular public, Authorization Code + PKCE S256 ; redirections exactes, aucun wildcard, implicit flow et password grant désactivés. Client API audience sigec-api ; vérifier issuer exact, signature via JWKS, algorithmes autorisés, expiration, not-before et audience. Ne jamais accepter un ID token comme access token. Client Credentials distinct par simulateur, secrets et scopes séparés.

SEC-031 (P0) — MFA obligatoire pour tous comptes interactifs de démonstration ; TOTP au minimum, WebAuthn à évaluer. Comptes individuels, pas de comptes partagés. Politique proposée : mot de passe minimum 14 caractères, blocage des mots de passe compromis si disponible, limitation des tentatives et récupération via procédure contrôlée. Aucun mot de passe dans les seeds Git. Enrôlement MFA vérifié et codes de récupération protégés.

SEC-032 (P0) — Durées proposées : access token 5 min, inactivité 15 min, session maximale 8 h ; réauthentification pour actions sensibles selon ADR. Tokens en mémoire, jamais localStorage ; BFF avec cookies Secure, HttpOnly et SameSite à évaluer. Déconnexion OIDC, révocation refresh token et désactivation locale immédiate des habilitations. Les JWT déjà émis peuvent rester valides jusqu'à expiration : vérifier statut local à chaque commande et lecture sensible. Tester expiration, révocation et rotation JWKS.

## 5. Autorisations et cloisonnement

SEC-040 (P0) — RBAC pour permissions et ABAC pour pays, institution, agence, état et action. Refus par défaut. Le subject OIDC est associé à une identité locale et à un identifiant stable de personne. Les rôles du token ne suffisent pas : vérifier affectations actives côté serveur. Aucun header ou identifiant fourni par le client ne confère de droit. Filtrer avant pagination, agrégation et export.

SEC-041 (P0) — BANK_MAKER crée et soumet dans sa banque ; BANK_CHECKER décide dans sa banque sans auto-approbation ; NATIONAL_REVIEWER traite son pays ; REGIONAL_SUPERVISOR supervise le périmètre régional autorisé ; REGULATORY_MAKER propose et simule ; REGULATORY_CHECKER approuve ; AUDITOR lit les preuves autorisées sans mutation ; ADMIN gère les comptes et paramètres techniques sans décision métier implicite ; OPS exploite sans accès métier ordinaire ; INTEGRATION_CLIENT ne traite que ses messages. Les deux rôles réglementaires et OPS sont des extensions proposées à consolider avec les documents 08 et 09.

SEC-042 (P0) — Vérifier autorisation objet pour GET, POST, fichiers, rapports, tâches et notifications. Les identifiants UUID ne sont pas un contrôle d'accès. 404 pour objet hors périmètre ; 403 pour action interdite sur objet accessible. RLS PostgreSQL en défense supplémentaire : rôle applicatif non propriétaire, sans BYPASSRLS, contexte transactionnel SET LOCAL issu de l'identité vérifiée, politique de refus sans contexte ; tester pool et traitements batch. Ne pas activer RLS partiellement en prétendant couvrir tous les domaines.

## 6. Maker-Checker et moteur réglementaire

SEC-050 (P0) — Brouillon modifiable par Maker habilité ; soumission fige contenu, périmètre, date d'effet et empreinte. Checker distinct par identifiant de personne, y compris comptes multiples ; décision motivée, vérification du hash et version sous verrou. Interdire auto-approbation, changement de contenu après soumission, activation manuelle hors circuit et suppression des versions historiques. Retrait et correction passent par une nouvelle demande approuvée.

SEC-051 (P0) — DSL déclaratif typé, opérateurs autorisés, limites de profondeur, taille, temps et nombre d'opérations. Aucun Java, SQL, SpEL ou script libre fourni par l'administrateur. Valider unités, devises, dates, types, conflits et références. Bloquer en cas de règle obligatoire manquante ou ambiguë. Simulation isolée sans mutation financière ; journaliser son lancement et conserver les preuves requises.

SEC-052 (P0) — Mutation, décision, audit et événement outbox atomiques. Activation programmée idempotente et contrôlée par date d'effet approuvée. Échec audit ou outbox obligatoire : rollback. Échec SMTP après commit : reprise, alerte interne, aucune annulation de la décision. Aucun paramétrage ne désactive ces invariants.

## 7. Sécurité des API et du frontend

SEC-060 (P0) — HTTPS uniquement ; TLS 1.2 minimum, préférer 1.3. Certificat valide et renouvellement surveillé. HSTS après vérification HTTPS, CSP restrictive, frame-ancestors none, nosniff, Referrer-Policy et Permissions-Policy. CORS limité aux origines exactes ; pas de wildcard avec credentials. CSRF pour authentification par cookies. Angular échappe les contenus ; proscrire bypassSecurityTrust sans revue.

SEC-061 (P0) — DTO explicites, validation Bean Validation, listes de champs et tris autorisés, requêtes JPA paramétrées. Refuser champs inattendus sensibles et mass assignment. Limiter tailles, pagination (100), temps de traitement et débit par identité/IP selon route. Valeurs initiales à tester : 60 requêtes/minute par utilisateur pour lecture, 20 pour commandes ; seuils login plus stricts. Ne pas journaliser tokens ni corps complets. Erreurs RFC 9457 sans pile ou SQL.

SEC-062 (P0) — Idempotency-Key pour commandes POST, empreinte et périmètre client/institution/route ; même clé et contenu différent : 409. If-Match pour commandes sur ressource existante ; 428 absent, 412 obsolète. Vérifier droits avant restitution d'un résultat de rejeu. Identifiant externe unique, contrôles de montant, devise, état et corrélation ; aucun règlement réel. Utiliser mTLS et signature de messages si exigés par les futurs contrats institutionnels.

## 8. Données, chiffrement et secrets

SEC-070 (P0) — Classer public, interne, confidentiel, restreint. Données POC synthétiques uniquement ; identités de démonstration et journaux techniques restent à protéger. Chiffrer les communications et sauvegardes ; vérifier chiffrement des volumes selon offre d'hébergement, sans le présumer. Production : chiffrement au repos et clés sous contrôle institutionnel ; chiffrement applicatif sélectif après analyse des besoins de recherche.

SEC-071 (P0) — Secrets hors Git, images, logs et frontend. Fichiers montés avec permissions minimales ou gestionnaire dédié. .env.example contient uniquement placeholders. Secrets distincts DB migration/runtime, IAM, SMTP, intégration, sauvegarde. Rotation après incident, départ, exposition et périodiquement selon politique ; inventaire sans valeurs, propriétaire et date d'expiration. Révoquer avant de remplacer si compromis ; tester rotation sans fuite.

SEC-072 (P0) — PostgreSQL : rôle propriétaire/migration séparé, runtime sans DDL ni superuser, lecture audit distincte, backup dédié. Restreindre pg_hba.conf, réseau et connexions ; TLS si trafic hors hôte. Révoquer droits publics inutiles. Les migrations V002 et suivantes devront implémenter les protections non présentes dans V001 ; vérifier par tests SQL avec les rôles réels.

## 9. Documents et exports

SEC-080 (P0) — Upload privé, taille proposée 10 Mo, PDF et formats images autorisés après vérification MIME et signature ; nom généré côté serveur, aucun chemin utilisateur. Quarantaine avant disponibilité, antivirus si disponible ; sans contrôle opérationnel, désactiver upload public et utiliser fixtures sûres. Refuser exécutables, archives et macros. SHA-256 et métadonnées ; téléchargement autorisé à chaque demande ou URL signée courte et limitée.

SEC-081 (P0) — Export filtré par périmètre, volume plafonné, journalisation et expiration du lien. Neutraliser formules CSV commençant par =, +, -, @ ou caractères de contrôle selon stratégie testée. Ne pas inclure secrets ni données hors périmètre. En production, politique de rétention et destruction approuvée ; pas de purge ordinaire du journal POC.

## 10. Audit, preuves et supervision

SEC-090 (P0) — Toute mutation métier ou administrative réussie produit une trace atomique : acteur, personne, rôle, institution, action, objet, avant/après masqués, motif, horodatage UTC, résultat et correlationId. Fichiers : identifiant et hash, pas contenu. Échecs et refus via canal séparé. Tracer authentifications, exports, consultations audit, changements IAM, maintenance et reset. Les événements IAM/OS externes ne sont pas atomiques avec la transaction métier.

SEC-091 (P0) — Audit append-only pour runtime : INSERT uniquement sur tables d'écriture, aucun UPDATE/DELETE/TRUNCATE ; lecture par rôle dédié. Triggers et privilèges testés. Une empreinte chaînée ou export signé périodique vers stockage indépendant permet de détecter l'altération ; clés séparées, vérifier continuité et horodatage. Un DBA privilégié peut contourner des protections locales : ne pas promettre inviolabilité absolue. Reset conserve preuves.

SEC-092 (P0) — Logs structurés UTC et correlationId, rotation et accès restreint ; alertes sur refus répétés, échecs MFA, changement de privilèges, conflit réglementaire, panne audit, outbox bloquée, disque, certificat et sauvegarde. Actuator health minimal public si nécessaire ; détails et métriques privés. Ne pas exposer env, heapdump, configprops. Production : collecte SIEM indépendante, synchronisation horaire et règles de détection validées.

## 11. Notifications et interconnexions

SEC-100 (P0) — SMTP de test isolé, aucune adresse réelle ; messages sans secret ni données financières détaillées, lien authentifié. Événements réglementaires obligatoires : soumission, approbation, rejet, activation, retrait et échec. Outbox avec bail, retry borné, état ACCEPTED_SMTP distinct de livraison ; doublon possible après crash. Reprise manuelle auditée ; destinataires et modèles sensibles soumis à validation.

SEC-101 (P0) — Simulateurs identifiés individuellement, scopes minimaux, endpoints dédiés, validation de schéma, taille et anti-rejeu. Aucun appel arbitraire vers URL fournie par utilisateur. Allowlist des destinations, délais et circuit breaker ; mise en quarantaine des confirmations incohérentes. Production : réseau privé, certificats, gestion de clés, SLA et procédures de rapprochement à contractualiser.

## 12. Durcissement DigitalOcean et continuité

SEC-110 (P0) — Compte cloud sous contrôle du propriétaire, MFA, accès nominatifs, alertes de facturation et d'activité. Ubuntu LTS maintenu, mises à jour de sécurité, SSH par clé, root et mot de passe SSH désactivés après validation d'un accès de secours. Pare-feu cloud et hôte : 443 public, 80 uniquement redirection/ACME, SSH restreint. Vérifier depuis un réseau externe. Docker : non-root si possible, pas de privileged ni socket Docker exposé, limites ressources, images épinglées, volumes privés. Vérifier règles Docker qui peuvent contourner certains filtres hôte.

SEC-111 (P0) — Sauvegarde quotidienne chiffrée hors Droplet : DB, fichiers, IAM et configuration nécessaire ; clés séparées, accès restreint. RPO 24 h, RTO 4 h indicatifs. Restaurer dans environnement isolé, vérifier cohérence DB/documents, versions réglementaires, audit et comptes ; mesurer durée et perte. Tester avant démonstration. Snapshots seuls insuffisants. Production : résidence, rétention, PCA/PRA et redondance validés par BEAC.

## 13. DevSecOps et vulnérabilités

SEC-120 (P0) — Branche principale protégée, revue par second développeur pour sécurité et réglementation, CI Maven/Angular, tests JUnit/Testcontainers/Playwright, scan secrets, SAST, SCA, SBOM et scan images. Dépendances et actions CI épinglées ; registre privé, artefacts traçables, secrets CI à portée minimale. Ne pas exécuter de code non approuvé avec secrets de production. Déploiement manuel approuvé, rollback testé.

SEC-121 (P0) — Trier vulnérabilités par exploitabilité, exposition et impact. Proposition : critique exploitable bloquante avant exposition ; élevée corrigée avant recette ou exception documentée sans contournement P0 ; délais opérationnels 24 h pour confinement critique, 7 jours pour élevée, 30 jours pour moyenne, à valider. Re-scanner après correction. Pentest indépendant avant production ; aucun test intrusif sur SI BEAC sans autorisation.

## 14. Gestion des incidents

SEC-130 (P0) — Détecter, qualifier, contenir, préserver preuves, éradiquer, restaurer et tirer les enseignements. Responsable technique coordonne ; propriétaire décide interruption et communication ; auditeur conserve preuves. En cas de fuite de secret : révoquer, isoler, vérifier journaux, remplacer et tester. En cas de suspicion de règle altérée : suspendre les commandes concernées, préserver versions et audit, vérifier empreintes et approbations, corriger par circuit contrôlé. Ne jamais effacer les traces pour restaurer.

SEC-131 (P0) — Fiche incident : ID, UTC, détecteur, actifs, périmètre, gravité, chronologie, preuves, décisions, responsables, rétablissement et actions correctives. Contacts et délais de notification institutionnels à définir ; ne pas inventer de délai légal. Exercice sur table avant présentation et canal d'alerte indépendant de SMTP.

## 15. Recette de sécurité et critères de sortie

ST01 — Token absent, expiré, mauvais issuer/audience : 401. ST02 — Accès croisé banque/pays par ID, liste, export, document : aucun résultat hors périmètre. ST03 — Maker et Checker même personne via deux comptes : refus. ST04 — Modification après soumission ou activation sans approbation : refus. ST05 — Panne audit/outbox : rollback intégral. ST06 — SMTP indisponible : décision conservée, retry et alerte. ST07 — UPDATE/DELETE/TRUNCATE audit par runtime : refus. ST08 — Rejeu identique puis contenu différent : résultat initial puis 409. ST09 — Deux décisions concurrentes : une seule valide. ST10 — Injection SQL/XSS et champs inattendus : rejet ou échappement. ST11 — Upload interdit ou hors périmètre : refus. ST12 — RLS sans contexte et réutilisation connexion : aucune fuite. ST13 — Désactivation utilisateur : accès sensible refusé. ST14 — Scan ports : seuls ports autorisés visibles. ST15 — Scan secrets et dépendances : aucun secret ni critique exploitable. ST16 — Restauration : RPO/RTO mesurés et preuves cohérentes. ST17 — Reset : audit préservé. ST18 — DSL trop complexe ou contradictoire : blocage. ST19 — Export CSV malveillant : aucune formule active. ST20 — Message externe falsifié ou doublon : quarantaine ou traitement idempotent.

Chaque test doit conserver date, version Git, environnement, acteur, résultat attendu/observé et preuve expurgée. Tous les tests P0 applicables réussis avant exposition ; les fonctions non implémentées sont désactivées, jamais déclarées conformes. T13–T16 des documents 01/02 restent bloquants. Aucun test n'a été exécuté dans le cadre de cette rédaction.

## 16. Traçabilité et décisions ouvertes

F09/F09 bis → SEC-090/091, ST05/07/17 ; F11 → SEC-050/051/052/100, ST03/04/06/18 ; TEC-040–042 → SEC-030–042, ST01/02/13 ; TEC-100–102 → SEC-060–062/101, ST08/09/20 ; TEC-130–152 → SEC-110–131, ST14–16. Document 06 : compléter V002 privilèges, RLS et immuabilité ; document 08 : consolider scopes et DTO ; document 09 : états de sécurité et erreurs ; document 11 : commandes de déploiement ; document 12 : automatiser ST01–20.

Arbitrages à valider : BFF ou tokens en mémoire, versions exactes des référentiels, politique IAM institutionnelle, résidence et rétention, PKI/mTLS, gestionnaire de secrets, SIEM, chiffrement des volumes, seuils d'alerte et exigences d'homologation. Les durées et limites proposées sont techniques, non des exigences réglementaires BEAC. Le POC ne doit pas être présenté comme un système certifié ou prêt à traiter des données réelles.
