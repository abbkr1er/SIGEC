# SIGEC — Backlog et feuille de route de développement
Version 1.0 | 26 décembre 2026 | Projet précontractuel

## 1. Cadre et hypothèses
POC évolutif, monolithe modulaire Java 21/Spring Boot, Angular, PostgreSQL, Keycloak. Données fictives exclusivement. Le délai de 20 jours ouvrés est une cible ambitieuse, non un engagement. Hypothèse de planification : un développeur principal assisté de Codex et un relecteur humain disponible; réestimation aux jours 2, 6, 9 et 13. Les tickets P1 ne consomment aucune capacité réservée aux P0. Aucun connecteur réel ni homologation BEAC dans v0.1.

## 2. Priorités et gouvernance
P0 : parcours de démonstration et invariants non négociables. P1 : enrichissements si capacité restante. P2 : pilote et production. Product owner valide le périmètre et les règles fictives; développeur réalise; relecteur indépendant contrôle les changements; responsable sécurité valide l'ouverture. Codex propose du code mais ne signe ni recette ni décision réglementaire. Toute réduction de périmètre est documentée; les contrôles audit, isolation, Maker-Checker et notifications restent obligatoires.

## 3. Definition of Ready
Ticket identifié, référence documentaire, résultat observable, dépendances satisfaites, données de test, décision ouverte résolue ou hypothèse approuvée. Pour une règle : préciser portée, date d'effet, version, formule, cas limites et référence fictive. Pour une API : schéma, droits, erreurs, idempotence et concurrence. Un ticket non prêt reste bloqué.

## 4. Definition of Done
Code et tests associés, revue humaine, compilation et CI vertes, aucune régression P0, migrations testées sur base vierge et existante, documentation et OpenAPI synchronisés, audit et contrôle d'accès vérifiés, preuves archivées sans secrets. Les statuts sont TODO, READY, IN_PROGRESS, REVIEW, BLOCKED, DONE. DONE exige une preuve réelle, jamais une déclaration de Codex seule.

## 5. Cadence et capacité
Chaque matin : vérifier dépendances et sélectionner un ticket. Chaque soir : commit, résultats des commandes, tests non exécutés, risques, reste à faire. Limiter le travail en cours à un ticket par développeur. Réserver au moins 20 % de capacité aux corrections et revues; si insuffisant, décaler le jalon. Les jours indiquent une séquence cible, pas des estimations horaires validées. Le chemin critique passe par migrations, IAM, audit, moteur réglementaire, export, recette et déploiement.

## 6. Jalons
J2 : dépôt et CI reproductibles. J6 : socle sécurisé et isolation prouvée. J9 : moteur configurable et Maker-Checker testés. J13 : export complet et rétrocession réconciliée. J17 : parcours secondaires, tableaux de bord et simulateurs. J20 : décision Go/No-Go. En cas de retard, retirer les P1 puis replanifier les parcours secondaires avec validation explicite; ne jamais présenter un module incomplet comme opérationnel.

## 7. Backlog détaillé
Les fiches ci-dessous sont importables via JSON ou CSV. Les références numériques renvoient aux documents du kit; Txx renvoie aux scénarios du document 01 repris dans le document 12. Les dépendances sont des prérequis de réalisation, non une estimation de durée.

### SIG-001 — Figer ADR et versions
Priorité P0 | Jour 1 | Epic Socle | TODO

En tant que responsable socle, je veux figer ADR et versions afin de disposer d’un résultat vérifiable.

Acceptation : Matrice de compatibilité Java 21, Spring, Angular, PostgreSQL et Keycloak approuvée; dépendances verrouillées.

Dépendances : aucune. Références : 02,03,04.

### SIG-002 — Résoudre précision décimale
Priorité P0 | Jour 1 | Epic Socle | TODO

En tant que responsable socle, je veux résoudre précision décimale afin de disposer d’un résultat vérifiable.

Acceptation : ADR NUMERIC(24,8) proposé; SQL, API et tests alignés après validation; aucune perte silencieuse.

Dépendances : SIG-001. Références : 02,06,08,12.

### SIG-003 — Initialiser monorepo
Priorité P0 | Jour 1 | Epic Socle | TODO

En tant que responsable socle, je veux initialiser monorepo afin de disposer d’un résultat vérifiable.

Acceptation : Arborescence canonique et AGENTS.md présents; compilation Maven et Angular reproductible.

Dépendances : SIG-001. Références : 04.

### SIG-004 — Pipeline CI
Priorité P0 | Jour 2 | Epic Socle | TODO

En tant que responsable socle, je veux pipeline CI afin de disposer d’un résultat vérifiable.

Acceptation : Build, tests, scan secrets et dépendances bloquent les merges en échec.

Dépendances : SIG-003. Références : 10,12.

### SIG-005 — Compose local
Priorité P0 | Jour 2 | Epic Socle | TODO

En tant que responsable socle, je veux compose local afin de disposer d’un résultat vérifiable.

Acceptation : Services privés démarrent avec healthchecks; aucun secret dans Git.

Dépendances : SIG-003. Références : 11.

### SIG-006 — Contrats communs
Priorité P0 | Jour 2 | Epic Socle | TODO

En tant que responsable socle, je veux contrats communs afin de disposer d’un résultat vérifiable.

Acceptation : Problem Details, correlation ID, pagination, validation et montants décimaux testés.

Dépendances : SIG-003. Références : 08.

### SIG-007 — Migrations Flyway
Priorité P0 | Jour 3 | Epic Données | TODO

En tant que responsable données, je veux migrations Flyway afin de disposer d’un résultat vérifiable.

Acceptation : V001 exécutée sur PostgreSQL vierge; migration suivante pour contraintes et privilèges; tests de migration.

Dépendances : SIG-002, SIG-005. Références : 06.

### SIG-008 — Isolation physique
Priorité P0 | Jour 3 | Epic Données | TODO

En tant que responsable données, je veux isolation physique afin de disposer d’un résultat vérifiable.

Acceptation : RLS et FK de périmètre vérifiées avec rôle non propriétaire; aucun accès croisé.

Dépendances : SIG-007. Références : 06,10,T01.

### SIG-009 — Transactions et concurrence
Priorité P0 | Jour 3 | Epic Données | TODO

En tant que responsable données, je veux transactions et concurrence afin de disposer d’un résultat vérifiable.

Acceptation : Verrouillage/version et idempotence atomique; deux requêtes concurrentes ne doublent pas une opération.

Dépendances : SIG-007. Références : 08,12.

### SIG-010 — Audit transactionnel
Priorité P0 | Jour 4 | Epic Audit | TODO

En tant que responsable audit, je veux audit transactionnel afin de disposer d’un résultat vérifiable.

Acceptation : Mutation et audit avant/après atomiques; panne audit annule mutation; append-only pour rôle applicatif.

Dépendances : SIG-007, SIG-009. Références : 01,10,T13.

### SIG-011 — Outbox et SMTP
Priorité P0 | Jour 4 | Epic Audit | TODO

En tant que responsable audit, je veux outbox et SMTP afin de disposer d’un résultat vérifiable.

Acceptation : Événement persistant avec mutation; retry borné, statut et alerte; Mailpit reçoit message fictif.

Dépendances : SIG-010. Références : 01,12,T15.

### SIG-012 — Shell Angular
Priorité P0 | Jour 4 | Epic UI | TODO

En tant que responsable ui, je veux shell Angular afin de disposer d’un résultat vérifiable.

Acceptation : Navigation selon profil, états erreur/chargement, bandeau données fictives.

Dépendances : SIG-003, SIG-006. Références : 09.

### SIG-013 — Keycloak OIDC
Priorité P0 | Jour 5 | Epic IAM | TODO

En tant que responsable iam, je veux keycloak OIDC afin de disposer d’un résultat vérifiable.

Acceptation : PKCE, MFA, validation issuer/audience et expiration; aucun token dans localStorage.

Dépendances : SIG-005. Références : 10.

### SIG-014 — Identité et permissions
Priorité P0 | Jour 5 | Epic IAM | TODO

En tant que responsable iam, je veux identité et permissions afin de disposer d’un résultat vérifiable.

Acceptation : Personne stable distincte du compte; RBAC et périmètre contrôlés serveur.

Dépendances : SIG-008, SIG-013. Références : 05,10,T01.

### SIG-015 — Séparation des tâches
Priorité P0 | Jour 6 | Epic IAM | TODO

En tant que responsable iam, je veux séparation des tâches afin de disposer d’un résultat vérifiable.

Acceptation : Deux comptes d'une même personne ne peuvent approuver; admin technique sans droit réglementaire implicite.

Dépendances : SIG-014. Références : 10,T14.

### SIG-016 — Tests accès croisé
Priorité P0 | Jour 6 | Epic IAM | TODO

En tant que responsable iam, je veux tests accès croisé afin de disposer d’un résultat vérifiable.

Acceptation : Listes, détails, exports et actions refusent accès hors institution; preuves CI.

Dépendances : SIG-014, SIG-015. Références : 10,12.

### SIG-017 — Pays, devises, taux, calendriers
Priorité P0 | Jour 7 | Epic Référentiels | TODO

En tant que responsable référentiels, je veux pays, devises, taux, calendriers afin de disposer d’un résultat vérifiable.

Acceptation : Six pays chargés; taux datés et décimaux; calendrier déterministe.

Dépendances : SIG-007. Références : 05,13.

### SIG-018 — Institutions et comptes fictifs
Priorité P0 | Jour 7 | Epic Référentiels | TODO

En tant que responsable référentiels, je veux institutions et comptes fictifs afin de disposer d’un résultat vérifiable.

Acceptation : 12 banques et 36 identités provisionnées sans mot de passe partagé; MFA configuré.

Dépendances : SIG-014, SIG-017. Références : 13,T01.

### SIG-019 — Modèle déclaratif typé
Priorité P0 | Jour 8 | Epic Réglementation | TODO

En tant que responsable réglementation, je veux modèle déclaratif typé afin de disposer d’un résultat vérifiable.

Acceptation : Conditions, paramètres, exemptions et formules bornés; aucun script arbitraire.

Dépendances : SIG-007, SIG-017. Références : 07.

### SIG-020 — Résolution temporelle
Priorité P0 | Jour 8 | Epic Réglementation | TODO

En tant que responsable réglementation, je veux résolution temporelle afin de disposer d’un résultat vérifiable.

Acceptation : Version applicable, portée, priorité; absence ou conflit obligatoire bloque.

Dépendances : SIG-019. Références : 07,T16.

### SIG-021 — Cycle Maker-Checker
Priorité P0 | Jour 9 | Epic Réglementation | TODO

En tant que responsable réglementation, je veux cycle Maker-Checker afin de disposer d’un résultat vérifiable.

Acceptation : Soumission fige empreinte; approbation distincte; version active immuable; activation idempotente.

Dépendances : SIG-010, SIG-015, SIG-019, SIG-020. Références : 07,T14.

### SIG-022 — Simulation et notifications
Priorité P0 | Jour 9 | Epic Réglementation | TODO

En tant que responsable réglementation, je veux simulation et notifications afin de disposer d’un résultat vérifiable.

Acceptation : Comparaison 70/80 fictive sans mutation historique; notifications obligatoires et preuve d'exécution.

Dépendances : SIG-011, SIG-021. Références : 07,T15,T16.

### SIG-023 — Créer dossier et parties
Priorité P0 | Jour 10 | Epic Domiciliation | TODO

En tant que responsable domiciliation, je veux créer dossier et parties afin de disposer d’un résultat vérifiable.

Acceptation : Montant, devise, pièces, référence unique; validation des champs et audit.

Dépendances : SIG-017, SIG-018, SIG-020. Références : 01,08,T02.

### SIG-024 — Workflow de validation
Priorité P0 | Jour 10 | Epic Domiciliation | TODO

En tant que responsable domiciliation, je veux workflow de validation afin de disposer d’un résultat vérifiable.

Acceptation : Soumission et décision par personne distincte; transitions invalides refusées.

Dépendances : SIG-015, SIG-023. Références : 01,T02.

### SIG-025 — Saisie et contrôle
Priorité P0 | Jour 11 | Epic Transfert | TODO

En tant que responsable transfert, je veux saisie et contrôle afin de disposer d’un résultat vérifiable.

Acceptation : Justificatifs et règles évalués; TRF-001 bloqué sans pièce.

Dépendances : SIG-020, SIG-024. Références : 01,07,13.

### SIG-026 — Exécution simulée
Priorité P0 | Jour 11 | Epic Transfert | TODO

En tant que responsable transfert, je veux exécution simulée afin de disposer d’un résultat vérifiable.

Acceptation : Référence externe unique; rejeu sans double exécution; aucun mouvement réel.

Dépendances : SIG-009, SIG-025. Références : 08,12.

### SIG-027 — Obligations et échéances
Priorité P0 | Jour 12 | Epic Rapatriement | TODO

En tant que responsable rapatriement, je veux obligations et échéances afin de disposer d’un résultat vérifiable.

Acceptation : Obligation issue du dossier; échéance configurable; retard signalé.

Dépendances : SIG-024, SIG-020. Références : 07,13.

### SIG-028 — Encaissements partiels
Priorité P0 | Jour 12 | Epic Rapatriement | TODO

En tant que responsable rapatriement, je veux encaissements partiels afin de disposer d’un résultat vérifiable.

Acceptation : 600k puis 400k EUR soldent 1M; doublon refusé; audit.

Dépendances : SIG-009, SIG-027. Références : 05,13.

### SIG-029 — Calcul des obligations
Priorité P0 | Jour 13 | Epic Rétrocession | TODO

En tant que responsable rétrocession, je veux calcul des obligations afin de disposer d’un résultat vérifiable.

Acceptation : 420k et 280k EUR au taux fictif 70%; version et assiette conservées.

Dépendances : SIG-020, SIG-028. Références : 07,13.

### SIG-030 — Versements et rapprochement
Priorité P0 | Jour 13 | Epic Rétrocession | TODO

En tant que responsable rétrocession, je veux versements et rapprochement afin de disposer d’un résultat vérifiable.

Acceptation : Affectations sans double consommation; clôture seulement après confirmation.

Dépendances : SIG-029, SIG-026. Références : 05,07.

### SIG-031 — Demande et quota
Priorité P0 | Jour 14 | Epic Allocation | TODO

En tant que responsable allocation, je veux demande et quota afin de disposer d’un résultat vérifiable.

Acceptation : Réservation atomique; dépassement bloqué; décision motivée.

Dépendances : SIG-009, SIG-020. Références : 07,13.

### SIG-032 — Alertes et contrôles
Priorité P0 | Jour 14 | Epic Conformité | TODO

En tant que responsable conformité, je veux alertes et contrôles afin de disposer d’un résultat vérifiable.

Acceptation : Retard, conflit et pièce absente visibles; historique et résolution motivée.

Dépendances : SIG-020, SIG-027. Références : 07,09.

### SIG-033 — Pièces et accès
Priorité P0 | Jour 15 | Epic Documents | TODO

En tant que responsable documents, je veux pièces et accès afin de disposer d’un résultat vérifiable.

Acceptation : Taille/type contrôlés, stockage privé, téléchargement autorisé et audit.

Dépendances : SIG-014, SIG-023. Références : 10.

### SIG-034 — Écrans règles et audit
Priorité P0 | Jour 15 | Epic Gouvernance | TODO

En tant que responsable gouvernance, je veux écrans règles et audit afin de disposer d’un résultat vérifiable.

Acceptation : Comparaison versions, preuve, décisions, statut notifications; accès par rôle.

Dépendances : SIG-012, SIG-021, SIG-022. Références : 09.

### SIG-035 — Dashboard régional et national
Priorité P0 | Jour 16 | Epic Reporting | TODO

En tant que responsable reporting, je veux dashboard régional et national afin de disposer d’un résultat vérifiable.

Acceptation : Agrégats vérifiés par devise et périmètre; aucune addition multidevise brute.

Dépendances : SIG-028, SIG-030, SIG-032. Références : 09,12.

### SIG-036 — Dashboard banque
Priorité P0 | Jour 16 | Epic Reporting | TODO

En tant que responsable reporting, je veux dashboard banque afin de disposer d’un résultat vérifiable.

Acceptation : Dossiers et soldes limités à institution; filtres et drilldown.

Dépendances : SIG-012, SIG-024. Références : 09.

### SIG-037 — Simulateurs externes
Priorité P0 | Jour 17 | Epic Intégration | TODO

En tant que responsable intégration, je veux simulateurs externes afin de disposer d’un résultat vérifiable.

Acceptation : CBS, douanes, règlement et BEAC fictifs; timeout, doublon et erreur testés.

Dépendances : SIG-006, SIG-026. Références : 08,13.

### SIG-038 — Rapprochement
Priorité P0 | Jour 17 | Epic Intégration | TODO

En tant que responsable intégration, je veux rapprochement afin de disposer d’un résultat vérifiable.

Acceptation : Écarts identifiés; décision motivée et audit; rejeu sans duplication.

Dépendances : SIG-030, SIG-037. Références : 05,08.

### SIG-039 — Parcours E2E
Priorité P0 | Jour 18 | Epic Recette | TODO

En tant que responsable recette, je veux parcours E2E afin de disposer d’un résultat vérifiable.

Acceptation : EXP-001 complet et quatre scénarios secondaires; preuves Playwright.

Dépendances : SIG-024, SIG-026, SIG-028, SIG-030, SIG-031, SIG-032, SIG-033, SIG-034, SIG-035, SIG-036, SIG-038. Références : 12,13.

### SIG-040 — Sécurité et performance
Priorité P0 | Jour 18 | Epic Recette | TODO

En tant que responsable recette, je veux sécurité et performance afin de disposer d’un résultat vérifiable.

Acceptation : Tests P0, 20 utilisateurs, 10k dossiers, p95 lectures simples <2s; rapport réel.

Dépendances : SIG-016, SIG-039. Références : 10,12.

### SIG-041 — Droplet et HTTPS
Priorité P0 | Jour 19 | Epic Déploiement | TODO

En tant que responsable déploiement, je veux droplet et HTTPS afin de disposer d’un résultat vérifiable.

Acceptation : Pare-feu, TLS, services privés, secrets hors Git, accès restreint.

Dépendances : SIG-004, SIG-005, SIG-013, SIG-040. Références : 11.

### SIG-042 — Sauvegarde et restauration
Priorité P0 | Jour 19 | Epic Déploiement | TODO

En tant que responsable déploiement, je veux sauvegarde et restauration afin de disposer d’un résultat vérifiable.

Acceptation : Restauration isolée vérifiée; RPO 24h et RTO 4h mesurés.

Dépendances : SIG-041. Références : 11,12.

### SIG-043 — Répétition et décision Go/No-Go
Priorité P0 | Jour 20 | Epic Recette | TODO

En tant que responsable recette, je veux répétition et décision Go/No-Go afin de disposer d’un résultat vérifiable.

Acceptation : Tous P0 applicables réussis, aucune S1/S2, PV signé; sinon report.

Dépendances : SIG-039, SIG-040, SIG-042. Références : 12,16.

### SIG-044 — Livraison versionnée
Priorité P0 | Jour 20 | Epic Recette | TODO

En tant que responsable recette, je veux livraison versionnée afin de disposer d’un résultat vérifiable.

Acceptation : Tag v0.1, SBOM, preuves, runbook et limites; archive sans secrets.

Dépendances : SIG-043. Références : 04,11,12.

### SIG-045 — Exports avancés
Priorité P1 | Jour 16 | Epic Reporting | TODO

En tant que responsable reporting, je veux exports avancés afin de disposer d’un résultat vérifiable.

Acceptation : CSV/PDF contrôlés et réconciliés; pas de fuite de périmètre.

Dépendances : SIG-035. Références : 09.

### SIG-046 — Traduction exhaustive
Priorité P1 | Jour 17 | Epic UI | TODO

En tant que responsable ui, je veux traduction exhaustive afin de disposer d’un résultat vérifiable.

Acceptation : FR/EN vérifiés, navigation clavier et contrastes.

Dépendances : SIG-035. Références : 09.

### SIG-047 — Rapports planifiés
Priorité P1 | Jour 18 | Epic Reporting | TODO

En tant que responsable reporting, je veux rapports planifiés afin de disposer d’un résultat vérifiable.

Acceptation : Planification, statut et téléchargement autorisé.

Dépendances : SIG-035. Références : 09.

### SIG-048 — Connecteurs réels
Priorité P2 | Jour post-POC | Epic Institutionnel | TODO

En tant que responsable institutionnel, je veux connecteurs réels afin de disposer d’un résultat vérifiable.

Acceptation : Contrats BEAC approuvés, sandbox institutionnelle et tests homologués.

Dépendances : SIG-044. Références : 08.

### SIG-049 — HA et PRA
Priorité P2 | Jour post-POC | Epic Institutionnel | TODO

En tant que responsable institutionnel, je veux hA et PRA afin de disposer d’un résultat vérifiable.

Acceptation : Architecture cible, résidence, bascule et restauration validées.

Dépendances : SIG-044. Références : 10,11.

### SIG-050 — Homologation
Priorité P2 | Jour post-POC | Epic Institutionnel | TODO

En tant que responsable institutionnel, je veux homologation afin de disposer d’un résultat vérifiable.

Acceptation : Audit indépendant, recette institutionnelle et autorisation formelle.

Dépendances : SIG-044. Références : 10,12.

## 8. Versions et transition
v0.1 : POC synthétique, mono-serveur, accès restreint. v0.2 : démonstration institutionnelle ajustée après retours. v0.5 : pilote autorisé, périmètre et interfaces contractualisés. v0.9 : préproduction, homologation, PRA et tests de charge institutionnels. v1.0 : production après décision formelle BEAC. Les dates post-POC ne sont pas engagées.

## 9. Risques et arbitrages
R1 délai : réestimer après chaque jalon; reporter P1. R2 divergence décimale : ADR avant migration, tests limites et arrondis. R3 sécurité : aucun contournement; bloquer ouverture. R4 contrats externes inconnus : simulateurs clairement identifiés. R5 dépendances IA : commits courts, revue et tests; ne jamais accepter une sortie non vérifiée. R6 indisponibilité SMTP : outbox et reprise, pas de perte silencieuse. R7 perte Droplet : restauration hors serveur testée. R8 règles non validées : valeurs fictives et bandeau permanent.

## 10. Go/No-Go et livrables
Exiger 100 % des P0 applicables réussis, zéro anomalie S1/S2 ouverte, preuves d'isolation, audit atomique, séparation des personnes, notifications, restauration et calculs. Mesurer p95 sur lectures simples avec 20 utilisateurs et 10 000 dossiers; documenter environnement et résultat. Vérifier absence de données réelles et de secrets. Livrer tag Git, images identifiées, SBOM, rapport CI, PV de recette, inventaire des limites, procédure rollback et guide de démonstration. Si un critère obligatoire échoue : No-Go, correction et nouvelle recette.

## 11. Mode opératoire Codex
Lire AGENTS.md et références du ticket; inspecter le dépôt; proposer un plan limité; écrire tests et code; exécuter commandes; rapporter fichiers modifiés, preuves, écarts et tests non exécutés. Ne pas changer les contrats ou les règles sans ADR approuvé. Ne pas déployer automatiquement sur un serveur public. Un ticket par changement, revue avant fusion.
