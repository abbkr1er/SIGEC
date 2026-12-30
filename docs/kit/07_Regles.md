# SIGEC — Document 07 : Référentiel détaillé des règles métier et réglementaires

**Version 1.0 | Projet pour validation | 26 décembre 2026**


## 1. Objet et conventions

Référentiel V1.0 — 26 décembre 2026 — projet pour validation. Documents de référence : 01 V1.1, 02 à 06 V1.0. Les règles ci-dessous sont des spécifications de conception, non une transcription du droit en vigueur. Aucune valeur de simulation ne peut être publiée en production sans validation institutionnelle.

P0 : indispensable au POC ; P1 : extension. R : disposition réglementaire configurable ; O : politique organisationnelle configurable ; I : invariant technique non désactivable. Les identifiants RM sont stables et complètent les identifiants SIGEC-REG/AUD/NOT. Chaque règle possède un déclencheur, des entrées, un résultat et un test. Les paramètres sont des données versionnées, jamais des constantes métier dans Java ou SQL.


## 2. Contrat du moteur réglementaire

Entrée : type d’opération, identifiant de dossier, institution, pays, devise, date métier de référence, instant de connaissance, faits typés et identifiant de corrélation. Le contexte est construit côté serveur à partir des données autorisées, non accepté aveuglément du navigateur.

Sortie : décision PASS, BLOCK, REVIEW ou NOT_APPLICABLE, valeurs calculées, pièces exigées, échéances, motifs, identifiants des versions et empreinte des entrées. NOT_APPLICABLE exige une justification explicite ; une absence de règle requise est une erreur bloquante.

Catalogue : reg.rule, reg.rule_version, reg.parameter, reg.condition, reg.exemption, reg.rule_scope, reg.legal_text et reg.legal_reference. Les expressions JSONB sont validées par un schéma typé. Opérateurs autorisés : AND, OR, NOT, EQ, IN, LT, LE, GT, GE, ADD, SUB, MUL, DIV, MIN, MAX, ROUND, ADD_DAYS. Pas de scripts, accès réseau, SQL, réflexion ni boucles. Division par zéro, dépassement de précision et types incompatibles bloquent la publication ou l’exécution.


## 3. Résolution, temporalité et conflits

Sélectionner les versions approuvées et activées dont le périmètre et la période [début, fin) correspondent au contexte. La date de référence (contrat, encaissement, valeur ou décision) est elle-même définie par la règle approuvée. La date de connaissance distingue les règles publiées ultérieurement. Une version historique reste reproductible par son identifiant.

Appliquer les exemptions explicites puis la priorité approuvée dans chaque famille de décision. Ne jamais déduire une hiérarchie juridique de l’autorité ou de la spécificité géographique seule. Deux règles incompatibles de même priorité bloquent la décision ; les contrôles indépendants peuvent se cumuler. Les conflits sont recherchés avant publication et à l’exécution.

Les dispositions transitoires sont des conditions explicites. Une rétroactivité déclenche une analyse d’impact et une correction autorisée, jamais une réécriture silencieuse. Les calculs approuvés restent figés. Toute nouvelle décision doit utiliser une version cohérente ; si activation concurrente, revalider avant commit.


## 4. Référentiels et habilitations

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-REF-01 (I)

- Déclencheur : Saisie de montant

- Entrées / paramètres : Devise active, montant décimal

- Résultat : Refuser montant nul ou négatif et devise inconnue.

- Recette : 0 EUR refusé


### RM-REF-02 (O)

- Déclencheur : Conversion

- Entrées / paramètres : Source, date, sens du taux, arrondi

- Résultat : Exiger un taux positif approuvé et tracer sa référence.

- Recette : Taux absent : blocage


### RM-REF-03 (R)

- Déclencheur : Calcul échéance

- Entrées / paramètres : Calendrier versionné, jours ouvrés/calendaires, point de départ

- Résultat : Calculer la date avec convention de report approuvée.

- Recette : Jour férié : report configuré


### RM-ACC-01 (I)

- Déclencheur : Toute commande ou lecture

- Entrées / paramètres : Identité stable, rôle, institution, périmètre

- Résultat : Refuser hors périmètre, même via API.

- Recette : Banque A ne lit pas B


### RM-ACC-02 (I)

- Déclencheur : Validation

- Entrées / paramètres : Auteur et approbateur

- Résultat : Interdire auto-approbation même avec cumul de rôles.

- Recette : Même subject OIDC : refus


## 5. Domiciliation import/export

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-DOM-01 (R)

- Déclencheur : Soumission

- Entrées / paramètres : Sens, montant, devise, catégorie, seuil, exemptions

- Résultat : Déterminer obligation de domiciliation.

- Recette : Seuil fictif 10 000 : tester égalité


### RM-DOM-02 (R)

- Déclencheur : Soumission

- Entrées / paramètres : Liste des pièces par catégorie, conditions

- Résultat : Bloquer ou orienter vers examen selon règle.

- Recette : Facture requise absente


### RM-DOM-03 (R)

- Déclencheur : Création/validation

- Entrées / paramètres : Date contrat, délai, calendrier

- Résultat : Calculer échéance et enregistrer version.

- Recette : Délai modifié sans redéploiement


### RM-DOM-04 (I)

- Déclencheur : Création

- Entrées / paramètres : Institution, référence

- Résultat : Unicité de référence par institution.

- Recette : Doublon refusé


### RM-DOM-05 (O)

- Déclencheur : Transmission

- Entrées / paramètres : Circuit, rôles, étapes

- Résultat : Acheminer vers valideurs habilités.

- Recette : Étape sautée refusée


### RM-DOM-06 (R)

- Déclencheur : Amendement

- Entrées / paramètres : Conditions, pièces, délais

- Résultat : Réévaluer et soumettre nouvelle révision ; préserver historique.

- Recette : Montant amendé : nouvelle décision


## 6. Transferts internationaux

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-TRF-01 (R)

- Déclencheur : Soumission

- Entrées / paramètres : Motif, destination, catégorie, plafonds, exemptions

- Résultat : Décider admissibilité et pièces.

- Recette : Destination fictive restreinte


### RM-TRF-02 (R)

- Déclencheur : Rattachement

- Entrées / paramètres : Obligation de dossier, état, devise

- Résultat : Exiger dossier approuvé si applicable.

- Recette : Dossier absent : blocage


### RM-TRF-03 (R)

- Déclencheur : Approbation

- Entrées / paramètres : Plafond autorisé, cumul approuvé, montant demandé

- Résultat : Contrôler cumul sous verrou du dossier.

- Recette : 50 000 - 20 000 : reste 30 000


### RM-TRF-04 (I)

- Déclencheur : Confirmation externe

- Entrées / paramètres : Référence externe, empreinte, état

- Résultat : Séparer décision et règlement simulé ; idempotence.

- Recette : Rejeu sans double mouvement


### RM-TRF-05 (R)

- Déclencheur : Instruction

- Entrées / paramètres : Seuils, motif, circuit renforcé

- Résultat : Orienter vers niveau habilité.

- Recette : Montant au-dessus du seuil : examen


## 7. Rapatriement des recettes

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-REP-01 (R)

- Déclencheur : Domiciliation export approuvée

- Entrées / paramètres : Assiette, taux obligatoire, exemptions

- Résultat : Créer obligation selon règle.

- Recette : Assiette 1 M, taux fictif 100 %


### RM-REP-02 (R)

- Déclencheur : Création obligation

- Entrées / paramètres : Date de référence, délai, calendrier

- Résultat : Calculer échéance versionnée.

- Recette : Délai fictif 30 jours


### RM-REP-03 (I)

- Déclencheur : Approbation encaissement

- Entrées / paramètres : Montant, devise, dossier, référence externe

- Résultat : Cumul des encaissements approuvés uniquement ; même devise P0.

- Recette : 600 000 puis 400 000 : solde zéro


### RM-REP-04 (R)

- Déclencheur : Contrôle échéance

- Entrées / paramètres : Solde, date, tolérance, exemptions

- Résultat : Créer alerte si condition de retard vraie.

- Recette : Solde positif après échéance


### RM-REP-05 (I)

- Déclencheur : Affectation

- Entrées / paramètres : Encaissement, montant disponible

- Résultat : Empêcher double affectation et signaler excédent.

- Recette : Deux affectations concurrentes : une seule admissible


## 8. Rétrocession des devises

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-RET-01 (R)

- Déclencheur : Encaissement approuvé

- Entrées / paramètres : Catégorie, devise, exemptions, assiette

- Résultat : Déterminer base éligible.

- Recette : 600 000 dont 100 000 exemptés : base 500 000


### RM-RET-02 (R)

- Déclencheur : Calcul obligation

- Entrées / paramètres : Base, formule, taux, précision, arrondi

- Résultat : Calculer montant et conserver preuve.

- Recette : 600 000 × 70 % = 420 000


### RM-RET-03 (I)

- Déclencheur : Réservation base

- Entrées / paramètres : Encaissement, base déjà consommée

- Résultat : Empêcher double consommation, verrouiller agrégat.

- Recette : Deux demandes sur même base : refus seconde


### RM-RET-04 (R)

- Déclencheur : Création obligation

- Entrées / paramètres : Date de référence, délai, calendrier

- Résultat : Calculer échéance de rétrocession.

- Recette : Délai fictif modifiable


### RM-RET-05 (I)

- Déclencheur : Confirmation

- Entrées / paramètres : Montant confirmé, référence externe

- Résultat : Rapprocher sans modifier la décision approuvée.

- Recette : Écart : anomalie


### RM-RET-06 (R)

- Déclencheur : Nouvelle version

- Entrées / paramètres : Date effet, dispositions transitoires

- Résultat : Appliquer aux nouveaux faits selon règle ; conserver historique.

- Recette : 70 % puis 80 % : ancien calcul inchangé


## 9. Allocation de devises

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-FX-01 (R)

- Déclencheur : Soumission

- Entrées / paramètres : Motifs, catégories, pièces, critères

- Résultat : Déterminer admissibilité.

- Recette : Motif non éligible : refus motivé


### RM-FX-02 (R)

- Déclencheur : Instruction

- Entrées / paramètres : Quota, période, devise, priorité

- Résultat : Contrôler disponibilité simulée sous verrou.

- Recette : Quota insuffisant : examen


### RM-FX-03 (I)

- Déclencheur : Décision

- Entrées / paramètres : Demandé, accordé

- Résultat : 0 ≤ accordé ≤ demandé ; rejet ou accord partiel motivé.

- Recette : 100 000 USD / 60 000 : reliquat 40 000


### RM-FX-04 (R)

- Déclencheur : Décision

- Entrées / paramètres : Durée validité, calendrier

- Résultat : Calculer expiration de l’accord.

- Recette : Accord expiré : contrôle


### RM-FX-05 (I)

- Déclencheur : Confirmation

- Entrées / paramètres : Référence, décision, montant

- Résultat : Aucun débit réel ; rapprochement simulé.

- Recette : Rejeu idempotent


## 10. Conformité, reporting et intégrations

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-CMP-01 (R)

- Déclencheur : Contrôle périodique

- Entrées / paramètres : Critères, gravité, tolérances

- Résultat : Détecter anomalies et créer alerte.

- Recette : Retard détecté


### RM-CMP-02 (I)

- Déclencheur : Création alerte

- Entrées / paramètres : Dossier, type, règle

- Résultat : Une alerte active par combinaison ; réouverture motivée.

- Recette : Deux exécutions : une alerte


### RM-CMP-03 (R)

- Déclencheur : Analyse

- Entrées / paramètres : Critères, pondérations, seuils

- Résultat : Calculer score explicable ; aucune sanction automatique P0.

- Recette : Score au seuil : décision configurée


### RM-RPT-01 (R)

- Déclencheur : Production rapport

- Entrées / paramètres : Période, format, échéance, champs

- Résultat : Générer rapport selon modèle versionné.

- Recette : Changement fréquence sans code


### RM-RPT-02 (I)

- Déclencheur : Agrégation

- Entrées / paramètres : Devise, taux daté, périmètre

- Résultat : Ne pas sommer des devises différentes sans conversion.

- Recette : EUR + USD : conversion tracée


### RM-INT-01 (I)

- Déclencheur : Réception message

- Entrées / paramètres : Système, référence, empreinte

- Résultat : Rejeu identique : résultat précédent ; contenu différent : conflit.

- Recette : Même clé, autre montant : refus


### RM-INT-02 (R)

- Déclencheur : Rapprochement

- Entrées / paramètres : Tolérance, devise, date

- Résultat : Classer écart selon règle.

- Recette : Écart au seuil : résultat explicite


## 11. Gouvernance réglementaire

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-REG-01 (I)

- Déclencheur : Création version

- Entrées / paramètres : Référence juridique, motif, périmètre, paramètres

- Résultat : Exiger métadonnées et validation de types.

- Recette : Référence manquante : refus


### RM-REG-02 (I)

- Déclencheur : Soumission

- Entrées / paramètres : Simulation, empreinte, conflits

- Résultat : Figer contenu soumis ; refuser ambiguïté.

- Recette : Chevauchement incompatible : blocage


### RM-REG-03 (I)

- Déclencheur : Approbation/rejet

- Entrées / paramètres : Maker, Checker, habilitations, empreinte

- Résultat : Second utilisateur distinct ; décision motivée et atomique.

- Recette : Auto-approbation API : refus


### RM-REG-04 (I)

- Déclencheur : Modification soumise

- Entrées / paramètres : Révision et empreinte

- Résultat : Invalider validation précédente ; nouvelle soumission.

- Recette : Contenu modifié : ancienne décision invalide


### RM-REG-05 (I)

- Déclencheur : Activation

- Entrées / paramètres : Version approuvée, date effet, empreinte

- Résultat : Activer seulement version approuvée inchangée ; verrouiller famille.

- Recette : Deux activations incompatibles : refus


### RM-REG-06 (I)

- Déclencheur : Retrait/suspension/réactivation

- Entrées / paramètres : Demande, motif, Checker

- Résultat : Même circuit que création ; aucune édition directe.

- Recette : Retrait sans Checker : refus


### RM-REG-07 (I)

- Déclencheur : Exécution

- Entrées / paramètres : Versions, entrées, résultat, moteur

- Résultat : Persister preuve reproductible.

- Recette : Rejouer ancien calcul après changement


### RM-REG-08 (I)

- Déclencheur : Absence règle requise

- Entrées / paramètres : Famille, contexte

- Résultat : Bloquer sans valeur implicite ; alerter.

- Recette : Aucune règle applicable : blocage


## 12. Audit et notifications

Toutes les règles de cette section sont P0 sauf score de risque CMP-03 et formats de rapport extensibles RPT-01, dont la couverture avancée est P1. Les paramètres R sont soumis au circuit réglementaire ; les invariants I restent imposés côté serveur.


### RM-AUD-01 (I)

- Déclencheur : Toute mutation

- Entrées / paramètres : Acteur, objet, avant/après, motif, corrélation

- Résultat : Persister audit dans même transaction ; rollback si échec.

- Recette : Panne audit : aucune mutation


### RM-AUD-02 (I)

- Déclencheur : Refus, accès sensible, maintenance

- Entrées / paramètres : Identité, résultat, canal

- Résultat : Journaliser séparément les échecs et corréler IAM/infrastructure.

- Recette : Accès refusé tracé


### RM-AUD-03 (I)

- Déclencheur : Accès journal

- Entrées / paramètres : Rôle, périmètre, politique conservation

- Résultat : Interdire édition/suppression applicative ; tracer export.

- Recette : Admin ne peut effacer audit


### RM-AUD-04 (I)

- Déclencheur : Réinitialisation POC

- Entrées / paramètres : Ticket, acteur, périmètre

- Résultat : Conserver traces ; exclure secrets des valeurs avant/après.

- Recette : Reset conserve audit


### RM-NOT-01 (I)

- Déclencheur : Événement réglementaire

- Entrées / paramètres : Version, acteur, destinataires, modèle

- Résultat : Créer outbox atomiquement pour chaque événement obligatoire.

- Recette : Panne outbox : rollback


### RM-NOT-02 (O)

- Déclencheur : Envoi email

- Entrées / paramètres : Rôles destinataires, modèle, retries

- Résultat : SMTP test, destinataires contrôlés ; suivi des tentatives.

- Recette : SMTP indisponible : reprise


### RM-NOT-03 (I)

- Déclencheur : Configuration notification

- Entrées / paramètres : Politique, modèle, destinataires

- Résultat : Ne pas neutraliser événements obligatoires ; audit et double validation si sensible.

- Recette : Désactivation obligatoire refusée


## 13. Formules et précision financière

Utiliser BigDecimal et NUMERIC(24,8) pour les montants et écarts monétaires, NUMERIC(30,12) pour les taux de change (ADR-0002, document 06). Les valeurs intermédiaires utilisent une précision suffisante ; l’arrondi final est défini par devise et politique approuvée. Refuser les dépassements de capacité et de précision à l'entrée avant écriture, plutôt que tronquer ou arrondir silencieusement.

Rapatriement : obligation = formule approuvée(assiette, taux, exemptions) ; solde = max(0, obligation − encaissements approuvés affectés). Excédent = max(0, encaissements − obligation). Rétrocession : montant = ROUND(formule(base éligible, taux), précision, mode). Solde de règlement = obligation − confirmations rapprochées ; un excédent devient une anomalie.

Conversion : montant cible = montant source × taux exprimé en unités cible par unité source. Ne pas inverser implicitement un taux. Pour les échéances, préciser inclusion du jour initial, fuseau, calendrier et report. Exemple fictif : 600 000 EUR × 0,70 = 420 000 EUR ; 400 000 × 0,70 = 280 000 ; total 700 000 EUR. À 0,80, une nouvelle base de 600 000 donne 480 000 EUR ; la précédente reste 420 000.


## 14. Cycle de vie et notifications

BROUILLON → SOUMIS → APPROUVE → PROGRAMME (si futur) → ACTIVE → EXPIREE/RETIREE. REJETE impose une nouvelle révision. Une suspension ou réactivation est une demande distincte. Le contenu approuvé est immuable ; les états de publication sont historisés séparément. Le scheduler n’a aucun droit d’approbation.

Soumission : email au Checker ; rejet/retour : Maker ; approbation : Maker et responsables ; programmation, activation, retrait et échec d’activation : responsables concernés. Suspension et réactivation suivent les mêmes notifications. Les destinataires sont résolus par rôle et périmètre, puis figés pour traçabilité. Le message contient référence, version, événement, date, auteur et lien sécurisé, sans secrets.

Outbox et audit sont écrits avec la décision. SMTP intervient après commit ; échec SMTP ne révoque pas la décision. Réessais bornés, statut visible, alerte et reprise auditée. Clé stable événement/destinataire ; SMTP ne garantit pas exactement une livraison, un doublon de transport reste possible.


## 15. Recette et traçabilité

T01–T12 du document 01 restent applicables. T13 : vérifier toutes les mutations et rollback sur échec audit. T14 : taux 70 → 80 %, auto-approbation refusée, Checker distinct, activation future et historique inchangé. T15 : emails de chaque transition, panne SMTP, reprise et absence de secrets. T16 : modifier seuil, délai, formule et exemption sans redéploiement ; tester conflit et absence de règle.

Tests supplémentaires : borne exacte du seuil (inférieur, égal, supérieur), fin de validité exclusive, date future, calendrier férié, division par zéro, précision maximale, conflit de priorité, modification concurrente, accès hors institution, panne outbox, rejet puis nouvelle soumission, suspension et réactivation. Chaque test conserve identifiants RM, version, données, résultat attendu/obtenu et preuve.

Critère de sortie : aucun P0 critique en échec ; couverture des règles P0 par tests automatisés ; démonstration de changement réglementaire sans redéploiement et preuve de calcul historique. Les tests sont spécifiés, non exécutés.


## 16. Correspondance physique et décisions ouvertes

reg.rule/version/parameter/condition/exemption/rule_scope : catalogue et configuration ; reg.change_request/simulation/decision/activation : gouvernance ; reg.execution/executed_version : preuve. Les schémas audit et notify du document 06 portent les journaux et outbox. Les agrégats dom, transfer, rep, retro, fx, compliance restent propriétaires de leurs opérations.

À confirmer avec la BEAC : textes et articles applicables, hiérarchie juridique, assiettes, seuils, dates de référence, exceptions, modalités de sanctions, règles de conversion, formats réglementaires, rétention et destinataires. Les règles proposées ne constituent pas une validation juridique. Les processus entièrement nouveaux peuvent nécessiter une extension du moteur. Les migrations complémentaires et le moteur restent à implémenter.
