# Prompts par ticket

## SIG-001

Traiter SIG-001 — Figer ADR et versions (P0). Références : 02,03,04. Dépendances : aucune. Critère : Matrice de compatibilité Java 21, Spring, Angular, PostgreSQL et Keycloak approuvée; dépendances verrouillées. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-002

Traiter SIG-002 — Résoudre précision décimale (P0). Références : 02,06,08,12. Dépendances : SIG-001. Critère : ADR NUMERIC(24,8) proposé; SQL, API et tests alignés après validation; aucune perte silencieuse. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-003

Traiter SIG-003 — Initialiser monorepo (P0). Références : 04. Dépendances : SIG-001. Critère : Arborescence canonique et AGENTS.md présents; compilation Maven et Angular reproductible. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-004

Traiter SIG-004 — Pipeline CI (P0). Références : 10,12. Dépendances : SIG-003. Critère : Build, tests, scan secrets et dépendances bloquent les merges en échec. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-005

Traiter SIG-005 — Compose local (P0). Références : 11. Dépendances : SIG-003. Critère : Services privés démarrent avec healthchecks; aucun secret dans Git. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-006

Traiter SIG-006 — Contrats communs (P0). Références : 08. Dépendances : SIG-003. Critère : Problem Details, correlation ID, pagination, validation et montants décimaux testés. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-007

Traiter SIG-007 — Migrations Flyway (P0). Références : 06. Dépendances : SIG-002, SIG-005. Critère : V001 exécutée sur PostgreSQL vierge; migration suivante pour contraintes et privilèges; tests de migration. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-008

Traiter SIG-008 — Isolation physique (P0). Références : 06,10,T01. Dépendances : SIG-007. Critère : RLS et FK de périmètre vérifiées avec rôle non propriétaire; aucun accès croisé. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-009

Traiter SIG-009 — Transactions et concurrence (P0). Références : 08,12. Dépendances : SIG-007. Critère : Verrouillage/version et idempotence atomique; deux requêtes concurrentes ne doublent pas une opération. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-010

Traiter SIG-010 — Audit transactionnel (P0). Références : 01,10,T13. Dépendances : SIG-007, SIG-009. Critère : Mutation et audit avant/après atomiques; panne audit annule mutation; append-only pour rôle applicatif. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-011

Traiter SIG-011 — Outbox et SMTP (P0). Références : 01,12,T15. Dépendances : SIG-010. Critère : Événement persistant avec mutation; retry borné, statut et alerte; Mailpit reçoit message fictif. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-012

Traiter SIG-012 — Shell Angular (P0). Références : 09. Dépendances : SIG-003, SIG-006. Critère : Navigation selon profil, états erreur/chargement, bandeau données fictives. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-013

Traiter SIG-013 — Keycloak OIDC (P0). Références : 10. Dépendances : SIG-005. Critère : PKCE, MFA, validation issuer/audience et expiration; aucun token dans localStorage. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-014

Traiter SIG-014 — Identité et permissions (P0). Références : 05,10,T01. Dépendances : SIG-008, SIG-013. Critère : Personne stable distincte du compte; RBAC et périmètre contrôlés serveur. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-015

Traiter SIG-015 — Séparation des tâches (P0). Références : 10,T14. Dépendances : SIG-014. Critère : Deux comptes d'une même personne ne peuvent approuver; admin technique sans droit réglementaire implicite. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-016

Traiter SIG-016 — Tests accès croisé (P0). Références : 10,12. Dépendances : SIG-014, SIG-015. Critère : Listes, détails, exports et actions refusent accès hors institution; preuves CI. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-017

Traiter SIG-017 — Pays, devises, taux, calendriers (P0). Références : 05,13. Dépendances : SIG-007. Critère : Six pays chargés; taux datés et décimaux; calendrier déterministe. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-018

Traiter SIG-018 — Institutions et comptes fictifs (P0). Références : 13,T01. Dépendances : SIG-014, SIG-017. Critère : 12 banques et 36 identités provisionnées sans mot de passe partagé; MFA configuré. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-019

Traiter SIG-019 — Modèle déclaratif typé (P0). Références : 07. Dépendances : SIG-007, SIG-017. Critère : Conditions, paramètres, exemptions et formules bornés; aucun script arbitraire. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-020

Traiter SIG-020 — Résolution temporelle (P0). Références : 07,T16. Dépendances : SIG-019. Critère : Version applicable, portée, priorité; absence ou conflit obligatoire bloque. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-021

Traiter SIG-021 — Cycle Maker-Checker (P0). Références : 07,T14. Dépendances : SIG-010, SIG-015, SIG-019, SIG-020. Critère : Soumission fige empreinte; approbation distincte; version active immuable; activation idempotente. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-022

Traiter SIG-022 — Simulation et notifications (P0). Références : 07,T15,T16. Dépendances : SIG-011, SIG-021. Critère : Comparaison 70/80 fictive sans mutation historique; notifications obligatoires et preuve d'exécution. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-023

Traiter SIG-023 — Créer dossier et parties (P0). Références : 01,08,T02. Dépendances : SIG-017, SIG-018, SIG-020. Critère : Montant, devise, pièces, référence unique; validation des champs et audit. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-024

Traiter SIG-024 — Workflow de validation (P0). Références : 01,T02. Dépendances : SIG-015, SIG-023. Critère : Soumission et décision par personne distincte; transitions invalides refusées. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-025

Traiter SIG-025 — Saisie et contrôle (P0). Références : 01,07,13. Dépendances : SIG-020, SIG-024. Critère : Justificatifs et règles évalués; TRF-001 bloqué sans pièce. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-026

Traiter SIG-026 — Exécution simulée (P0). Références : 08,12. Dépendances : SIG-009, SIG-025. Critère : Référence externe unique; rejeu sans double exécution; aucun mouvement réel. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-027

Traiter SIG-027 — Obligations et échéances (P0). Références : 07,13. Dépendances : SIG-024, SIG-020. Critère : Obligation issue du dossier; échéance configurable; retard signalé. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-028

Traiter SIG-028 — Encaissements partiels (P0). Références : 05,13. Dépendances : SIG-009, SIG-027. Critère : 600k puis 400k EUR soldent 1M; doublon refusé; audit. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-029

Traiter SIG-029 — Calcul des obligations (P0). Références : 07,13. Dépendances : SIG-020, SIG-028. Critère : 420k et 280k EUR au taux fictif 70%; version et assiette conservées. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-030

Traiter SIG-030 — Versements et rapprochement (P0). Références : 05,07. Dépendances : SIG-029, SIG-026. Critère : Affectations sans double consommation; clôture seulement après confirmation. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-031

Traiter SIG-031 — Demande et quota (P0). Références : 07,13. Dépendances : SIG-009, SIG-020. Critère : Réservation atomique; dépassement bloqué; décision motivée. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-032

Traiter SIG-032 — Alertes et contrôles (P0). Références : 07,09. Dépendances : SIG-020, SIG-027. Critère : Retard, conflit et pièce absente visibles; historique et résolution motivée. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-033

Traiter SIG-033 — Pièces et accès (P0). Références : 10. Dépendances : SIG-014, SIG-023. Critère : Taille/type contrôlés, stockage privé, téléchargement autorisé et audit. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-034

Traiter SIG-034 — Écrans règles et audit (P0). Références : 09. Dépendances : SIG-012, SIG-021, SIG-022. Critère : Comparaison versions, preuve, décisions, statut notifications; accès par rôle. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-035

Traiter SIG-035 — Dashboard régional et national (P0). Références : 09,12. Dépendances : SIG-028, SIG-030, SIG-032. Critère : Agrégats vérifiés par devise et périmètre; aucune addition multidevise brute. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-036

Traiter SIG-036 — Dashboard banque (P0). Références : 09. Dépendances : SIG-012, SIG-024. Critère : Dossiers et soldes limités à institution; filtres et drilldown. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-037

Traiter SIG-037 — Simulateurs externes (P0). Références : 08,13. Dépendances : SIG-006, SIG-026. Critère : CBS, douanes, règlement et BEAC fictifs; timeout, doublon et erreur testés. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-038

Traiter SIG-038 — Rapprochement (P0). Références : 05,08. Dépendances : SIG-030, SIG-037. Critère : Écarts identifiés; décision motivée et audit; rejeu sans duplication. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-039

Traiter SIG-039 — Parcours E2E (P0). Références : 12,13. Dépendances : SIG-024, SIG-026, SIG-028, SIG-030, SIG-031, SIG-032, SIG-033, SIG-034, SIG-035, SIG-036, SIG-038. Critère : EXP-001 complet et quatre scénarios secondaires; preuves Playwright. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-040

Traiter SIG-040 — Sécurité et performance (P0). Références : 10,12. Dépendances : SIG-016, SIG-039. Critère : Tests P0, 20 utilisateurs, 10k dossiers, p95 lectures simples <2s; rapport réel. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-041

Traiter SIG-041 — Droplet et HTTPS (P0). Références : 11. Dépendances : SIG-004, SIG-005, SIG-013, SIG-040. Critère : Pare-feu, TLS, services privés, secrets hors Git, accès restreint. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-042

Traiter SIG-042 — Sauvegarde et restauration (P0). Références : 11,12. Dépendances : SIG-041. Critère : Restauration isolée vérifiée; RPO 24h et RTO 4h mesurés. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-043

Traiter SIG-043 — Répétition et décision Go/No-Go (P0). Références : 12,16. Dépendances : SIG-039, SIG-040, SIG-042. Critère : Tous P0 applicables réussis, aucune S1/S2, PV signé; sinon report. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-044

Traiter SIG-044 — Livraison versionnée (P0). Références : 04,11,12. Dépendances : SIG-043. Critère : Tag v0.1, SBOM, preuves, runbook et limites; archive sans secrets. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-045

Traiter SIG-045 — Exports avancés (P1). Références : 09. Dépendances : SIG-035. Critère : CSV/PDF contrôlés et réconciliés; pas de fuite de périmètre. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-046

Traiter SIG-046 — Traduction exhaustive (P1). Références : 09. Dépendances : SIG-035. Critère : FR/EN vérifiés, navigation clavier et contrastes. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-047

Traiter SIG-047 — Rapports planifiés (P1). Références : 09. Dépendances : SIG-035. Critère : Planification, statut et téléchargement autorisé. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-048

Traiter SIG-048 — Connecteurs réels (P2). Références : 08. Dépendances : SIG-044. Critère : Contrats BEAC approuvés, sandbox institutionnelle et tests homologués. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-049

Traiter SIG-049 — HA et PRA (P2). Références : 10,11. Dépendances : SIG-044. Critère : Architecture cible, résidence, bascule et restauration validées. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

## SIG-050

Traiter SIG-050 — Homologation (P2). Références : 10,12. Dépendances : SIG-044. Critère : Audit indépendant, recette institutionnelle et autorisation formelle. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.