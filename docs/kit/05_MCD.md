# SIGEC — Document 05 : Modèle conceptuel de données
Version 1.0 | 26 décembre 2026 | Projet pour validation
Références : documents 01 V1.1, 02–04 V1.0. Données exclusivement fictives.
## Document 05 / Modèle conceptuel de données

SIGEC • POC évolutif • Version 1.0 • 26 décembre 2026

Référentiel de conception pour validation. Ce modèle ne constitue ni un schéma SQL ni une réglementation officielle. Il reprend les documents 01 V1.1 et 02 à 04 V1.0.

## Sommaire

1. Conventions et invariants ; 2 à 13. Modèles par domaine ; 14. Associations transversales ; 15. Scénarios de validation et arbitrages.

Le modèle contient 71 entités conceptuelles proposées. Les identifiants techniques, types SQL, index et migrations seront précisés au document 06.

## 1. Conventions et invariants

Chaque entité possède un identifiant stable conceptuel, même lorsqu’il n’est pas répété dans le dictionnaire. Les cardinalités sont lues au bout de chaque association : 1 signifie exactement un, 0..1 facultatif, 0..N multiple, 1..N au moins un. Les associations porteuses d’attributs sont représentées par des entités associatives.

Les agrégats financiers portent institution propriétaire, devise, état, version de concurrence et références de provenance. Les montants sont décimaux exacts ; les instants UTC et dates métier sont distincts. Les états de décision et de règlement sont séparés. Aucun mouvement de fonds réel.

Les références entre modules sont des identifiants stables, jamais des entités JPA partagées. Les références polymorphes (type objet + identifiant) sont contrôlées via les API propriétaires ; le document 06 précisera les contraintes physiques. Les entités de preuve ne sont pas supprimées lors d’une désactivation ou d’un reset.

Les règles réglementaires sont configurables via DSL JSON typée, sans valeurs codées en dur. Les invariants de sécurité, notamment l’interdiction d’auto-approbation et l’audit obligatoire, ne sont pas désactivables.

## 2. Référentiels et institutions

Modules propriétaires : referential / institution. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| Pays | code ISO, nom, statut | Six pays CEMAC dans le jeu fictif. |
| Devise | code ISO, libellé, précision, statut | Précision monétaire explicite. |
| TauxChange | base, cotation, date référence, taux, source, statut | Taux positif ; paire distincte ; version datée. |
| Calendrier | nom, fuseau, version, validité | Version conservée pour le calcul des échéances. |
| JourCalendrier | date, nature, libellé | Une date par version de calendrier. |
| Institution | code, nom, type, statut, pays facultatif | Pays obligatoire pour banque et direction nationale ; siège régional sans pays de rattachement obligatoire. |
| Agence | code, nom, statut | Code unique dans institution. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| Pays | rattache | Institution | 0..1 | 0..N |
| Institution | possède | Agence | 1 | 0..N |
| Calendrier | définit | JourCalendrier | 1 | 0..N |
| Devise | base / cotation (2 liens) | TauxChange | 1 | 0..N |

```mermaid
erDiagram
  Pays |o--o{ Institution : "rattache"
  Institution ||--o{ Agence : "possède"
  Calendrier ||--o{ JourCalendrier : "définit"
  Devise ||--o{ TauxChange : "base / cotation (2 liens)"
```
## 3. Identités et habilitations

Modules propriétaires : access. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| Personne | identifiant stable, nom fictif, statut | Identité stable indépendante du login. |
| Compte | issuer, subject OIDC, type, statut | Couple issuer/subject unique ; aucun mot de passe. |
| Role | code, libellé, statut | Rôle ne vaut pas autorisation sans périmètre. |
| Permission | code, action, ressource | Code unique. |
| RolePermission | date début, date fin | Association historisée. |
| Perimetre | type, pays ou institution, mandat | Portée régionale explicite ; pas de portée implicite. |
| Habilitation | début, fin, statut, motif | Affectation datée compte/rôle/périmètre. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| Personne | identifie | Compte | 0..1 | 0..N |
| Compte | reçoit | Habilitation | 1 | 0..N |
| Role | attribue | Habilitation | 1 | 0..N |
| Perimetre | limite | Habilitation | 1 | 0..N |
| Role | inclut | RolePermission | 1 | 0..N |
| Permission | autorise | RolePermission | 1 | 0..N |

```mermaid
erDiagram
  Personne |o--o{ Compte : "identifie"
  Compte ||--o{ Habilitation : "reçoit"
  Role ||--o{ Habilitation : "attribue"
  Perimetre ||--o{ Habilitation : "limite"
  Role ||--o{ RolePermission : "inclut"
  Permission ||--o{ RolePermission : "autorise"
```
## 4. Catalogue réglementaire

Modules propriétaires : regulatory. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| TexteReglementaire | autorité, référence, article, date publication, source, empreinte | Autorités BEAC, COBAC, CEMAC/UMAC ; sources fictives au POC. |
| Regle | code, famille, description, type résultat | Identité stable du concept réglementaire. |
| VersionRegle | numéro, état, début/fin effet, priorité, empreinte, DSL, version DSL | Contenu approuvé immuable ; intervalle [début, fin). |
| ReferenceJuridique | article, portée, commentaire | Association entre texte et version. |
| ParametreRegle | nom, type, unité, valeur typée | Unique par version ; pas de code arbitraire. |
| ConditionRegle | expression typée, ordre, groupe | Expression bornée et validée. |
| ExemptionRegle | condition, effet, priorité | Exemption explicite et versionnée. |
| PorteeRegle | pays, institution/type, opération, devise, catégorie | Dimensions facultatives ; absence signifie tout pour la dimension. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| Regle | versionne | VersionRegle | 1 | 1..N |
| VersionRegle | justifie | ReferenceJuridique | 1 | 0..N |
| TexteReglementaire | source | ReferenceJuridique | 1 | 0..N |
| VersionRegle | configure | ParametreRegle | 1 | 0..N |
| VersionRegle | conditionne | ConditionRegle | 1 | 0..N |
| VersionRegle | exempte | ExemptionRegle | 1 | 0..N |
| VersionRegle | cible | PorteeRegle | 1 | 1..N |

```mermaid
erDiagram
  Regle ||--|{ VersionRegle : "versionne"
  VersionRegle ||--o{ ReferenceJuridique : "justifie"
  TexteReglementaire ||--o{ ReferenceJuridique : "source"
  VersionRegle ||--o{ ParametreRegle : "configure"
  VersionRegle ||--o{ ConditionRegle : "conditionne"
  VersionRegle ||--o{ ExemptionRegle : "exempte"
  VersionRegle ||--|{ PorteeRegle : "cible"
```
## 5. Gouvernance et exécution des règles

Modules propriétaires : regulatory / workflow. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| DemandeChangement | action, état, motif, empreinte soumise, date effet, maker personne | Création, modification, suspension, retrait, réactivation ; une cible versionnée. |
| SimulationRegle | date, contexte, résultat, empreinte testée, statut | Simulation liée au contenu exact soumis. |
| DecisionRegle | checker personne, date, décision, motif, empreinte | Checker distinct du maker ; décision terminale unique par soumission. |
| ActivationRegle | date prévue, date réelle, statut, erreur | Activation seulement après approbation ; incident tracé. |
| ExecutionRegle | objet métier, date référence, entrées filtrées, résultat, arrondi, version moteur, corrélation | Conserve la preuve exacte du calcul ; aucun recalcul destructif. |
| VersionExecutee | ordre, résultat intermédiaire, empreinte | Association entre exécution et version réellement utilisée. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| VersionRegle | cible | DemandeChangement | 1 | 0..N |
| DemandeChangement | teste | SimulationRegle | 1 | 0..N |
| DemandeChangement | statue | DecisionRegle | 1 | 0..1 |
| DemandeChangement | programme | ActivationRegle | 1 | 0..N |
| ExecutionRegle | applique | VersionExecutee | 1 | 1..N |
| VersionRegle | prouve | VersionExecutee | 1 | 0..N |

```mermaid
erDiagram
  VersionRegle ||--o{ DemandeChangement : "cible"
  DemandeChangement ||--o{ SimulationRegle : "teste"
  DemandeChangement ||--o| DecisionRegle : "statue"
  DemandeChangement ||--o{ ActivationRegle : "programme"
  ExecutionRegle ||--|{ VersionExecutee : "applique"
  VersionRegle ||--o{ VersionExecutee : "prouve"
```
## 6. Domiciliation et transferts

Modules propriétaires : domiciliation / transfer. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| Partie | référence, type, nom fictif, pays, institution propriétaire | Client ou bénéficiaire synthétique ; isolation banque. |
| Domiciliation | référence, sens, devise, montant, état, institution, client | Référence unique par institution. |
| VersionDomiciliation | numéro, contrat, facture, montant, échéance, date contrat | Historique des corrections et pièces ; une version courante. |
| Transfert | référence, donneur ordre, bénéficiaire, pays destination, devise, montant, motif, état | Lien domiciliation facultatif selon règle ; aucun paiement réel. |
| ExecutionTransfert | référence externe, montant, devise, date, état règlement | Décision distincte de confirmation ; idempotence. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| Partie | client | Domiciliation | 1 | 0..N |
| Domiciliation | historise | VersionDomiciliation | 1 | 1..N |
| Domiciliation | rattache | Transfert | 0..1 | 0..N |
| Partie | donneur / bénéficiaire (2 liens) | Transfert | 1 | 0..N |
| Transfert | simule | ExecutionTransfert | 1 | 0..N |

```mermaid
erDiagram
  Partie ||--o{ Domiciliation : "client"
  Domiciliation ||--|{ VersionDomiciliation : "historise"
  Domiciliation |o--o{ Transfert : "rattache"
  Partie ||--o{ Transfert : "donneur / bénéficiaire (2 liens)"
  Transfert ||--o{ ExecutionTransfert : "simule"
```
## 7. Rapatriement et rétrocession

Modules propriétaires : repatriation / retrocession. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| ObligationRapatriement | montant attendu, devise, échéance, état, exécution règle | Issue d’une domiciliation export ; correction versionnée. |
| Encaissement | référence externe, date valeur, date déclaration, montant, devise, état, institution | Référence externe unique par institution. |
| AffectationRecette | montant affecté, date, état | P0 : un encaissement affecté à une seule obligation ; extension multi-affectation à valider. |
| ObligationRetrocession | base éligible, montant dû, devise, échéance, exécution règle, état | Base non consommée deux fois ; calcul figé. |
| VersementRetrocession | référence, montant, devise, date, état règlement | Versement simulé, confirmation séparée. |
| AffectationVersement | montant, date, état | Somme affectée limitée au versement et au dû. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| Domiciliation | génère | ObligationRapatriement | 1 | 0..N |
| ObligationRapatriement | reçoit | AffectationRecette | 1 | 0..N |
| Encaissement | affecte | AffectationRecette | 1 | 0..1 |
| AffectationRecette | génère | ObligationRetrocession | 1 | 0..N |
| ObligationRetrocession | apure | AffectationVersement | 1 | 0..N |
| VersementRetrocession | finance | AffectationVersement | 1 | 0..N |

```mermaid
erDiagram
  Domiciliation ||--o{ ObligationRapatriement : "génère"
  ObligationRapatriement ||--o{ AffectationRecette : "reçoit"
  Encaissement ||--o| AffectationRecette : "affecte"
  AffectationRecette ||--o{ ObligationRetrocession : "génère"
  ObligationRetrocession ||--o{ AffectationVersement : "apure"
  VersementRetrocession ||--o{ AffectationVersement : "finance"
```
## 8. Allocation de devises

Modules propriétaires : allocation. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| DemandeAllocation | référence, institution, devise, montant demandé, motif, échéance, état | Montant positif. |
| DecisionAllocation | montant accordé, motif, date, décideur, version, état | Accord entre zéro et demandé ; décision historique. |
| Quota | périmètre, devise, période, plafond, version règle | Paramétrable ; P1 si gestion avancée. |
| ReservationQuota | montant, état, date | Pas de dépassement concurrent du plafond. |
| ConfirmationAllocation | référence externe, montant, date, état | Aucun débit de réserves réelles. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| DemandeAllocation | statue | DecisionAllocation | 1 | 0..N |
| DecisionAllocation | réserve | ReservationQuota | 1 | 0..N |
| Quota | consomme | ReservationQuota | 1 | 0..N |
| DecisionAllocation | confirme | ConfirmationAllocation | 1 | 0..N |

```mermaid
erDiagram
  DemandeAllocation ||--o{ DecisionAllocation : "statue"
  DecisionAllocation ||--o{ ReservationQuota : "réserve"
  Quota ||--o{ ReservationQuota : "consomme"
  DecisionAllocation ||--o{ ConfirmationAllocation : "confirme"
```
## 9. Workflow, conformité et pièces

Modules propriétaires : workflow / compliance / document. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| InstanceWorkflow | type objet, identifiant objet, version circuit, état | Une instance active par objet et circuit. |
| TacheWorkflow | étape, rôle requis, assignation, état, échéance | Périmètre contrôlé au serveur. |
| DecisionWorkflow | acteur, date, ancien/nouvel état, motif | Append-only ; pas d’auto-validation. |
| Controle | objet, date, résultat, exécution règle | Contrôle répétable et corrélé. |
| Alerte | type, gravité, état, responsable, date, clé déduplication | Une alerte active par objet/type/règle. |
| HistoriqueAlerte | action, acteur, motif, date | Résolution et réouverture historisées. |
| Document | type, propriétaire, classification, statut | Métadonnées seulement. |
| VersionDocument | numéro, empreinte, taille, MIME, clé stockage, statut analyse | Fichier privé ; remplacement non destructif. |
| LienDocument | type objet, identifiant, version objet, finalité | Pièce liée à la version métier exacte. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| InstanceWorkflow | orchestre | TacheWorkflow | 1 | 0..N |
| TacheWorkflow | décide | DecisionWorkflow | 1 | 0..N |
| Controle | détecte | Alerte | 1 | 0..N |
| Alerte | historise | HistoriqueAlerte | 1 | 0..N |
| Document | versionne | VersionDocument | 1 | 1..N |
| VersionDocument | justifie | LienDocument | 1 | 0..N |

```mermaid
erDiagram
  InstanceWorkflow ||--o{ TacheWorkflow : "orchestre"
  TacheWorkflow ||--o{ DecisionWorkflow : "décide"
  Controle ||--o{ Alerte : "détecte"
  Alerte ||--o{ HistoriqueAlerte : "historise"
  Document ||--|{ VersionDocument : "versionne"
  VersionDocument ||--o{ LienDocument : "justifie"
```
## 10. Audit transversal

Modules propriétaires : audit. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| EvenementAudit | UUID, UTC, acteur stable, type acteur, rôle, institution, action, objet, version, résultat, canal, motif, corrélation, ticket | Append-only ; acteur système identifié ; aucune suppression applicative. |
| DetailAudit | champ, avant filtré, après filtré, type valeur, référence version | Secrets exclus ; masquage explicite. |
| AncrageAudit | période, empreinte, emplacement indépendant, statut vérification | Renforcement proposé ; ne garantit pas seul une inviolabilité DBA. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| EvenementAudit | détaille | DetailAudit | 1 | 0..N |
| AncrageAudit | couvre | EvenementAudit | 0..1 | 0..N |

```mermaid
erDiagram
  EvenementAudit ||--o{ DetailAudit : "détaille"
  AncrageAudit |o--o{ EvenementAudit : "couvre"
```
## 11. Notifications et emails

Modules propriétaires : notification. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| PolitiqueNotification | événement, canal, périmètre, version, statut | Événements réglementaires obligatoires non désactivables. |
| ModeleMessage | code, version, langue, sujet, corps | Version figée à la préparation. |
| DestinatairePolitique | rôle ou groupe, périmètre, type destinataire | Modification auditée et contrôle renforcé. |
| EvenementOutbox | clé stable, type, objet, corrélation, date, payload filtré, état | Inséré atomiquement avec mutation et audit. |
| Notification | canal, modèle versionné, état, date, messageId | Envoi après commit ; une notification par clé logique. |
| DestinataireNotification | adresse de test, compte, type, état | Instantané du destinataire ; données protégées. |
| TentativeEnvoi | numéro, date, résultat, erreur filtrée, prochaine échéance | Historique append-only ; doublon SMTP possible. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| PolitiqueNotification | cible | DestinatairePolitique | 1 | 1..N |
| ModeleMessage | rend | Notification | 1 | 0..N |
| EvenementOutbox | déclenche | Notification | 1 | 0..N |
| Notification | adresse | DestinataireNotification | 1 | 1..N |
| DestinataireNotification | historise | TentativeEnvoi | 1 | 0..N |

```mermaid
erDiagram
  PolitiqueNotification ||--|{ DestinatairePolitique : "cible"
  ModeleMessage ||--o{ Notification : "rend"
  EvenementOutbox ||--o{ Notification : "déclenche"
  Notification ||--|{ DestinataireNotification : "adresse"
  DestinataireNotification ||--o{ TentativeEnvoi : "historise"
```
## 12. Intégrations et rapprochements

Modules propriétaires : integration / reconciliation. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| SystemeExterne | code, type, statut, périmètre | Simulateurs uniquement. |
| MessageIntegration | sens, clé idempotence, empreinte, référence externe, corrélation, état, date | Même clé et empreinte : rejeu sans effet ; contenu différent refusé. |
| LotRapprochement | période, source, statut, date | Traitement reproductible. |
| LigneRapprochement | référence interne/externe, montant, devise, écart, état | Écart non confirmé automatiquement. |
| DecisionRapprochement | acteur, date, motif, résultat | Correction motivée, historisée. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| SystemeExterne | échange | MessageIntegration | 1 | 0..N |
| LotRapprochement | contient | LigneRapprochement | 1 | 1..N |
| MessageIntegration | alimente | LigneRapprochement | 0..1 | 0..N |
| LigneRapprochement | résout | DecisionRapprochement | 1 | 0..N |

```mermaid
erDiagram
  SystemeExterne ||--o{ MessageIntegration : "échange"
  LotRapprochement ||--|{ LigneRapprochement : "contient"
  MessageIntegration |o--o{ LigneRapprochement : "alimente"
  LigneRapprochement ||--o{ DecisionRapprochement : "résout"
```
## 13. Reporting et restitutions

Modules propriétaires : reporting. Dictionnaire conceptuel (attributs métier principaux).

| Entité | Attributs | Contraintes |
| --- | --- | --- |
| DefinitionRapport | code, version, filtres, format, fréquence, périmètre | Configuration versionnée ; formats nouveaux hors primitives à développer. |
| ExecutionRapport | période, date référence, filtres, acteur, état, taux utilisés | Instantané reproductible selon sources conservées. |
| ExportRapport | format, empreinte, clé stockage, date expiration | Accès et export audités ; fichier privé. |

### Associations et cardinalités
| Entité A | Association | Entité B | A | B |
| --- | --- | --- | --- | --- |
| DefinitionRapport | exécute | ExecutionRapport | 1 | 0..N |
| ExecutionRapport | produit | ExportRapport | 1 | 0..N |

```mermaid
erDiagram
  DefinitionRapport ||--o{ ExecutionRapport : "exécute"
  ExecutionRapport ||--o{ ExportRapport : "produit"
```
## 14. Associations transversales

| Origine | Cible | Cardinalité / contrainte |
| --- | --- | --- |
| Institution | Domiciliation, Transfert, Encaissement, DemandeAllocation | 1 institution par objet ; 0..N objets par institution. |
| Devise | Tous montants financiers | 1 devise par montant ; 0..N montants par devise. |
| ExecutionRegle | ObligationRapatriement, ObligationRetrocession, Controle | 1 exécution justificative par calcul approuvé ; 0..N calculs par exécution selon résultat. |
| Personne | DemandeChangement, DecisionRegle | 1 personne maker / checker ; 0..N décisions par personne ; identités distinctes. |
| Objet métier | InstanceWorkflow, Controle, LienDocument | 0..N associations ; chaque association référence exactement un objet autorisé. |
| Objet muté | EvenementAudit | 1..N traces pour chaque objet muté ; référence stable même après suppression. |
| DemandeChangement / ActivationRegle | EvenementOutbox | 1..N événements pour les transitions réglementaires notifiables ; corrélation stable. |
| Pays / Institution | Perimetre, PorteeRegle | 0..1 référence par dimension ; cohérence pays/institution obligatoire. |

Les cardinalités minimales liées aux états (par exemple référence juridique obligatoire à la soumission) sont vérifiées par les services métier. Une version réglementaire en brouillon peut ne pas avoir encore de référence juridique ; une version soumise doit en avoir au moins une. Une exécution en échec faute de règle est tracée comme incident de contrôle, sans résultat réglementaire valide.

Une décision réglementaire et son audit et événement outbox sont atomiques. Les échecs SMTP après commit ne révoquent pas la décision ; ils déclenchent reprise et alerte indépendante. Les refus sont journalisés hors transaction annulée. Les modifications IAM et infrastructure ont des journaux protégés corrélables.

## 15. Scénarios de validation et arbitrages

| Test | Résultat attendu |
| --- | --- |
| MCD-AC-01 | Deux comptes de la même personne ne peuvent valider sa propre demande. |
| MCD-AC-02 | Une version active ne peut être éditée ; une nouvelle version approuvée conserve la précédente. |
| MCD-AC-03 | Deux règles concurrentes ambiguës bloquent le calcul ; aucune valeur par défaut cachée. |
| MCD-AC-04 | Une recette fictive de 600 000 EUR avec taux fictif 70 % produit 420 000 EUR ; un changement ultérieur ne modifie pas la preuve. |
| MCD-AC-05 | Deux recettes de 600 000 et 400 000 EUR apurent une obligation fictive de 1 000 000 EUR ; rejeu sans double comptage. |
| MCD-AC-06 | Échec audit ou outbox obligatoire : rollback de la mutation ; refus journalisé séparément. |
| MCD-AC-07 | SMTP indisponible : événement durable, tentatives historisées, alerte ; aucune adresse réelle. |
| MCD-AC-08 | Un utilisateur banque ne voit ni données ni rapports d’une autre institution. |
| MCD-AC-09 | Réinitialisation POC : traces conservées ; références historiques lisibles. |
| MCD-AC-10 | Approbations concurrentes : une seule décision terminale par soumission. |

Arbitrages proposés : spécialisation par agrégats distincts plutôt qu’une table dossier universelle ; une affectation recette par encaissement en P0 ; quotas avancés P1 ; siège régional sans pays obligatoire. À valider : regroupements multi-recettes, gestion des devises croisées, règles transitoires, rétention et archivage, nomenclatures et circuits institutionnels.

Traçabilité : F01–F11, F09 bis, SIGEC-REG-001 à 016, SIGEC-AUD-001 à 005 et SIGEC-NOT-001/002. Les scénarios sont des critères de recette, non des résultats de tests. Le document 06 devra traduire ces associations en contraintes, transactions et migrations Flyway.
