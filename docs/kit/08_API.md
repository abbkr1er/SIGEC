# SIGEC — Document 08 : Spécifications API REST

Version 1.0 | 26 décembre 2026 | Projet pour validation

## 1. Objet et périmètre

Contrat initial du POC, aligné sur les documents 01 à 07. Les noms publics ne reproduisent pas les tables SQL. Les systèmes BEAC, CBS, douanes et règlement sont simulés. Aucun transfert réel. Les routes ci-dessous sont proposées et les DTO métier doivent être affinés avant génération des contrôleurs.

## 2. Conventions HTTP

Préfixe /api/v1. JSON UTF-8, UUID opaques, dates ISO 8601, UTC pour les instants. Montants, écarts et taux en chaînes décimales, jamais en float : NUMERIC(24,8) pour les montants et écarts monétaires, NUMERIC(30,12) pour les taux de change, BigDecimal côté Java (ADR-0002). Les valeurs hors précision ou capacité sont refusées avant écriture ; la précision de devise et l'arrondi des calculs sont contrôlés par règle versionnée. GET sans mutation. POST crée ou déclenche une commande. 201 avec Location pour création ; 202 signifie accepté, non exécuté. Les listes sont paginées à partir de zéro, taille maximale 100, tri sur liste autorisée et ordre stable par id.

## 3. Identité et autorisation

Angular utilise OIDC Authorization Code + PKCE. Vérifier signature, issuer, audience, expiration et habilitations locales à chaque requête. Le périmètre pays/institution est déterminé côté serveur ; aucun en-tête client ne confère un droit. Contrôle objet et action sur toutes les routes. Un compte machine utilise client credentials, audience dédiée et scope sigec.integration ; mTLS à évaluer avec la BEAC. Aucun token dans les logs. 401 sans identité, 403 sans droit, 404 pour objet hors périmètre. Maker et Checker distincts par identifiant de personne stable, même avec plusieurs comptes.

## 4. Idempotence et concurrence

Toute commande POST exige Idempotency-Key. Clé isolée par client, institution, méthode et route ; empreinte du corps canonique et de la cible. Même clé et même contenu : résultat original après vérification des droits ; contenu différent : 409. Réservation atomique de clé, mutation, audit et outbox dans une transaction. Les commandes sur une ressource existante exigent If-Match, ETag opaque fort ; 428 absent, 412 obsolète. Pour rejeu identique, restituer le résultat avant contrôle de version, après contrôle des droits. Conservation des clés à définir selon horizon de rejeu. Les confirmations externes ont aussi un eventId unique durable.

## 5. Erreurs et contrôles

RFC 9457 application/problem+json : type, title, status, detail, instance, code, correlationId. 400 JSON ou champ invalide, dont syntaxe, signe, précision ou capacité décimale (`INVALID_DECIMAL`) ; 409 état incompatible ; 422 règle bloquante ; 429 limitation avec Retry-After ; 503 indisponibilité. Une entrée décimale invalide est refusée avant conversion ou écriture. Ne jamais exposer SQL, pile Java, secrets ou données hors périmètre. Codes stables proposés : INVALID_DECIMAL, RULE_MISSING, RULE_CONFLICT, SELF_APPROVAL, INVALID_STATE, DUPLICATE_EVENT, STALE_VERSION, AUDIT_UNAVAILABLE. Un échec audit annule la mutation.

## 6. Cycle métier

Créer dossier EXPORT, soumettre, décider, déclarer encaissement, calculer rétrocession, soumettre et approuver, demander règlement simulé, recevoir confirmation et rapprocher. Le serveur vérifie état, montant résiduel, devise et version réglementaire à chaque étape. Les décisions nécessitent un motif. Aucun appel de règlement externe dans la transaction SQL ; utiliser outbox et traiter les confirmations de façon idempotente. Les états et règles du document 07 priment sur les libellés génériques du contrat.

## 7. Administration réglementaire

Créer une règle puis une version brouillon. La définition JSON doit être validée par le DSL typé du document 07 : aucun script libre. Simuler sans modifier les opérations. Soumettre fige le contenu et son empreinte ; approbation par personne distincte ; activation programmée côté serveur à la date approuvée. Retrait soumis à une nouvelle demande et approbation, jamais suppression directe. Les résultats de simulation et demandes de retrait nécessitent des DTO dédiés lors de la consolidation du contrat. Conserver versions, entrées, décisions et preuves.

## 8. Audit et notifications

Toute mutation réussie produit un événement audit avant/après dans la même transaction. Les événements réglementaires obligatoires alimentent l’outbox ; worker SMTP avec reprises bornées, état accepté SMTP distinct de livraison. Les routes audit sont en lecture seule et filtrées. Retry notification ne change pas la décision métier et ne doit pas dupliquer les destinataires déjà traités. Les politiques obligatoires ne peuvent être désactivées.

## 9. Interconnexions et rapprochement

Les confirmations simulées contiennent eventId, externalReference, subjectId, status, amount, currency et valueDate. Vérifier identité machine, association au système externe, correspondance montant/devise, anti-rejeu et état. Mettre en quarantaine les messages incohérents. Un 202 confirme la réception durable uniquement. Reconciliation-batches lance un traitement asynchrone et une décision motivée sur les écarts. Les protocoles réels, signatures, formats et SLA sont à négocier.

## 10. Documents et reporting

Le contrat initial documents crée les métadonnées et empreinte SHA-256 ; le transport binaire, contrôle antivirus, taille et URLs temporaires feront l’objet d’un contrat dédié avant implémentation. Les exports sont générés dans le périmètre autorisé, avec instant de référence et version des règles. Aucun fichier réel dans le POC. Les rapports longs seront traités en arrière-plan.

## 11. Recette et intégration continue

Valider OpenAPI 3.1, générer clients TypeScript et tests de contrat, vérifier compilation et compatibilité avec Spring. Tester : 401 sans token ; 404 hors institution ; 412 version périmée ; 409 clé réutilisée avec corps différent ; 422 règle absente ; auto-approbation refusée ; audit indisponible rollback ; SMTP indisponible reprise ; événement dupliqué sans double comptabilisation ; montant décimal exact. Les simulateurs doivent couvrir rejet, délai, doublon et réponse tardive. Aucun test serveur exécuté à ce stade.

## 12. Catalogue des opérations

108 opérations proposées. Les schémas de requête et réponse sont dans 08_OpenAPI/openapi.yaml. Les DTO génériques constituent un point de départ, non un contrat métier final.

### Référentiels

- GET /countries — Lister les ressources visibles. Entrée : —. Réponse : 200 CountriesPage. En-têtes : aucun spécifique.

- GET /countries/{id} — Consulter la ressource. Entrée : —. Réponse : 200 CountriesView. En-têtes : aucun spécifique.

- POST /countries — Créer une ressource. Entrée : CountriesCreate. Réponse : 201 CountriesView. En-têtes : Idempotency-Key.

- GET /currencies — Lister les ressources visibles. Entrée : —. Réponse : 200 CurrenciesPage. En-têtes : aucun spécifique.

- GET /currencies/{id} — Consulter la ressource. Entrée : —. Réponse : 200 CurrenciesView. En-têtes : aucun spécifique.

- POST /currencies — Créer une ressource. Entrée : CurrenciesCreate. Réponse : 201 CurrenciesView. En-têtes : Idempotency-Key.

- GET /exchange-rates — Lister les ressources visibles. Entrée : —. Réponse : 200 ExchangeRatesPage. En-têtes : aucun spécifique.

- GET /exchange-rates/{id} — Consulter la ressource. Entrée : —. Réponse : 200 ExchangeRatesView. En-têtes : aucun spécifique.

- POST /exchange-rates — Créer une ressource. Entrée : ExchangeRatesCreate. Réponse : 201 ExchangeRatesView. En-têtes : Idempotency-Key.

- POST /exchange-rates/{id}/submit — Submit. Entrée : Action. Réponse : 200 ExchangeRatesView. En-têtes : If-Match Idempotency-Key.

- POST /exchange-rates/{id}/approve — Approve. Entrée : Action. Réponse : 200 ExchangeRatesView. En-têtes : If-Match Idempotency-Key.

- POST /exchange-rates/{id}/reject — Reject. Entrée : Action. Réponse : 200 ExchangeRatesView. En-têtes : If-Match Idempotency-Key.

- GET /calendars — Lister les ressources visibles. Entrée : —. Réponse : 200 CalendarsPage. En-têtes : aucun spécifique.

- GET /calendars/{id} — Consulter la ressource. Entrée : —. Réponse : 200 CalendarsView. En-têtes : aucun spécifique.

- POST /calendars — Créer une ressource. Entrée : CalendarsCreate. Réponse : 201 CalendarsView. En-têtes : Idempotency-Key.

### Institutions

- GET /institutions — Lister les ressources visibles. Entrée : —. Réponse : 200 InstitutionsPage. En-têtes : aucun spécifique.

- GET /institutions/{id} — Consulter la ressource. Entrée : —. Réponse : 200 InstitutionsView. En-têtes : aucun spécifique.

- POST /institutions — Créer une ressource. Entrée : InstitutionsCreate. Réponse : 201 InstitutionsView. En-têtes : Idempotency-Key.

- GET /branches — Lister les ressources visibles. Entrée : —. Réponse : 200 BranchesPage. En-têtes : aucun spécifique.

- GET /branches/{id} — Consulter la ressource. Entrée : —. Réponse : 200 BranchesView. En-têtes : aucun spécifique.

- POST /branches — Créer une ressource. Entrée : BranchesCreate. Réponse : 201 BranchesView. En-têtes : Idempotency-Key.

### Habilitations

- GET /grants — Lister les ressources visibles. Entrée : —. Réponse : 200 GrantsPage. En-têtes : aucun spécifique.

- GET /grants/{id} — Consulter la ressource. Entrée : —. Réponse : 200 GrantsView. En-têtes : aucun spécifique.

- POST /grants — Créer une ressource. Entrée : GrantsCreate. Réponse : 201 GrantsView. En-têtes : Idempotency-Key.

- POST /grants/{id}/revoke — Revoke. Entrée : Action. Réponse : 200 GrantsView. En-têtes : If-Match Idempotency-Key.

### Domiciliation

- GET /dossiers — Lister les ressources visibles. Entrée : —. Réponse : 200 DossiersPage. En-têtes : aucun spécifique.

- GET /dossiers/{id} — Consulter la ressource. Entrée : —. Réponse : 200 DossiersView. En-têtes : aucun spécifique.

- POST /dossiers — Créer une ressource. Entrée : DossiersCreate. Réponse : 201 DossiersView. En-têtes : Idempotency-Key.

- POST /dossiers/{id}/submit — Submit. Entrée : Action. Réponse : 200 DossiersView. En-têtes : If-Match Idempotency-Key.

- POST /dossiers/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 DossiersView. En-têtes : If-Match Idempotency-Key.

- GET /parties — Lister les ressources visibles. Entrée : —. Réponse : 200 PartiesPage. En-têtes : aucun spécifique.

- GET /parties/{id} — Consulter la ressource. Entrée : —. Réponse : 200 PartiesView. En-têtes : aucun spécifique.

- POST /parties — Créer une ressource. Entrée : PartiesCreate. Réponse : 201 PartiesView. En-têtes : Idempotency-Key.

### Transferts

- GET /transfers — Lister les ressources visibles. Entrée : —. Réponse : 200 TransfersPage. En-têtes : aucun spécifique.

- GET /transfers/{id} — Consulter la ressource. Entrée : —. Réponse : 200 TransfersView. En-têtes : aucun spécifique.

- POST /transfers — Créer une ressource. Entrée : TransfersCreate. Réponse : 201 TransfersView. En-têtes : Idempotency-Key.

- POST /transfers/{id}/submit — Submit. Entrée : Action. Réponse : 200 TransfersView. En-têtes : If-Match Idempotency-Key.

- POST /transfers/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 TransfersView. En-têtes : If-Match Idempotency-Key.

- POST /transfers/{id}/execute — Execute. Entrée : Action. Réponse : 202 TransfersView. En-têtes : If-Match Idempotency-Key.

### Rapatriement

- GET /repatriations — Lister les ressources visibles. Entrée : —. Réponse : 200 RepatriationsPage. En-têtes : aucun spécifique.

- GET /repatriations/{id} — Consulter la ressource. Entrée : —. Réponse : 200 RepatriationsView. En-têtes : aucun spécifique.

- POST /repatriations — Créer une ressource. Entrée : RepatriationsCreate. Réponse : 201 RepatriationsView. En-têtes : Idempotency-Key.

- POST /repatriations/{id}/submit — Submit. Entrée : Action. Réponse : 200 RepatriationsView. En-têtes : If-Match Idempotency-Key.

- POST /repatriations/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 RepatriationsView. En-têtes : If-Match Idempotency-Key.

- POST /dossiers/{id}/repatriations — Déclarer un encaissement lié au dossier. Entrée : RepatriationsCreate. Réponse : 201 RepatriationsView. En-têtes : If-Match Idempotency-Key.

### Rétrocession

- GET /retrocession — Lister les ressources visibles. Entrée : —. Réponse : 200 RetrocessionPage. En-têtes : aucun spécifique.

- GET /retrocession/{id} — Consulter la ressource. Entrée : —. Réponse : 200 RetrocessionView. En-têtes : aucun spécifique.

- POST /retrocession — Créer une ressource. Entrée : RetrocessionCreate. Réponse : 201 RetrocessionView. En-têtes : Idempotency-Key.

- POST /retrocession/{id}/submit — Submit. Entrée : Action. Réponse : 200 RetrocessionView. En-têtes : If-Match Idempotency-Key.

- POST /retrocession/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 RetrocessionView. En-têtes : If-Match Idempotency-Key.

- POST /retrocession/{id}/settlement — Settlement. Entrée : Action. Réponse : 202 RetrocessionView. En-têtes : If-Match Idempotency-Key.

- POST /repatriations/{id}/retrocession — Calculer une obligation de rétrocession. Entrée : Action. Réponse : 201 RetrocessionView. En-têtes : If-Match Idempotency-Key.

### Allocation

- GET /fx-requests — Lister les ressources visibles. Entrée : —. Réponse : 200 FxRequestsPage. En-têtes : aucun spécifique.

- GET /fx-requests/{id} — Consulter la ressource. Entrée : —. Réponse : 200 FxRequestsView. En-têtes : aucun spécifique.

- POST /fx-requests — Créer une ressource. Entrée : FxRequestsCreate. Réponse : 201 FxRequestsView. En-têtes : Idempotency-Key.

- POST /fx-requests/{id}/submit — Submit. Entrée : Action. Réponse : 200 FxRequestsView. En-têtes : If-Match Idempotency-Key.

- POST /fx-requests/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 FxRequestsView. En-têtes : If-Match Idempotency-Key.

- POST /fx-requests/{id}/reserve — Reserve. Entrée : Action. Réponse : 200 FxRequestsView. En-têtes : If-Match Idempotency-Key.

- POST /fx-requests/{id}/confirm — Confirm. Entrée : Action. Réponse : 200 FxRequestsView. En-têtes : If-Match Idempotency-Key.

### Conformité

- GET /alerts — Lister les ressources visibles. Entrée : —. Réponse : 200 AlertsPage. En-têtes : aucun spécifique.

- GET /alerts/{id} — Consulter la ressource. Entrée : —. Réponse : 200 AlertsView. En-têtes : aucun spécifique.

- POST /alerts/{id}/assign — Assign. Entrée : Action. Réponse : 200 AlertsView. En-têtes : If-Match Idempotency-Key.

- POST /alerts/{id}/resolve — Resolve. Entrée : Action. Réponse : 200 AlertsView. En-têtes : If-Match Idempotency-Key.

### Workflow

- GET /tasks — Lister les ressources visibles. Entrée : —. Réponse : 200 TasksPage. En-têtes : aucun spécifique.

- GET /tasks/{id} — Consulter la ressource. Entrée : —. Réponse : 200 TasksView. En-têtes : aucun spécifique.

- POST /tasks/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 TasksView. En-têtes : If-Match Idempotency-Key.

### Réglementation

- GET /regulatory/rules — Lister les ressources visibles. Entrée : —. Réponse : 200 RegulatoryRulesPage. En-têtes : aucun spécifique.

- GET /regulatory/rules/{id} — Consulter la ressource. Entrée : —. Réponse : 200 RegulatoryRulesView. En-têtes : aucun spécifique.

- POST /regulatory/rules — Créer une ressource. Entrée : RegulatoryRulesCreate. Réponse : 201 RegulatoryRulesView. En-têtes : Idempotency-Key.

- GET /regulatory/versions — Lister les ressources visibles. Entrée : —. Réponse : 200 RegulatoryVersionsPage. En-têtes : aucun spécifique.

- GET /regulatory/versions/{id} — Consulter la ressource. Entrée : —. Réponse : 200 RegulatoryVersionsView. En-têtes : aucun spécifique.

- POST /regulatory/versions — Créer une ressource. Entrée : RegulatoryVersionsCreate. Réponse : 201 RegulatoryVersionsView. En-têtes : Idempotency-Key.

- POST /regulatory/versions/{id}/simulate — Simulate. Entrée : Action. Réponse : 200 RegulatoryVersionsView. En-têtes : If-Match Idempotency-Key.

- POST /regulatory/versions/{id}/submit — Submit. Entrée : Action. Réponse : 200 RegulatoryVersionsView. En-têtes : If-Match Idempotency-Key.

- POST /regulatory/versions/{id}/approve — Approve. Entrée : Action. Réponse : 200 RegulatoryVersionsView. En-têtes : If-Match Idempotency-Key.

- POST /regulatory/versions/{id}/reject — Reject. Entrée : Action. Réponse : 200 RegulatoryVersionsView. En-têtes : If-Match Idempotency-Key.

- POST /regulatory/versions/{id}/withdraw — Withdraw. Entrée : Action. Réponse : 200 RegulatoryVersionsView. En-têtes : If-Match Idempotency-Key.

- GET /regulatory/legal-texts — Lister les ressources visibles. Entrée : —. Réponse : 200 RegulatoryLegalTextsPage. En-têtes : aucun spécifique.

- GET /regulatory/legal-texts/{id} — Consulter la ressource. Entrée : —. Réponse : 200 RegulatoryLegalTextsView. En-têtes : aucun spécifique.

- POST /regulatory/legal-texts — Créer une ressource. Entrée : RegulatoryLegalTextsCreate. Réponse : 201 RegulatoryLegalTextsView. En-têtes : Idempotency-Key.

### Documents

- GET /documents — Lister les ressources visibles. Entrée : —. Réponse : 200 DocumentsPage. En-têtes : aucun spécifique.

- GET /documents/{id} — Consulter la ressource. Entrée : —. Réponse : 200 DocumentsView. En-têtes : aucun spécifique.

- POST /documents — Créer une ressource. Entrée : DocumentsCreate. Réponse : 201 DocumentsView. En-têtes : Idempotency-Key.

### Audit

- GET /audit/events — Lister les ressources visibles. Entrée : —. Réponse : 200 AuditEventsPage. En-têtes : aucun spécifique.

- GET /audit/events/{id} — Consulter la ressource. Entrée : —. Réponse : 200 AuditEventsView. En-têtes : aucun spécifique.

### Notifications

- GET /notifications — Lister les ressources visibles. Entrée : —. Réponse : 200 NotificationsPage. En-têtes : aucun spécifique.

- GET /notifications/{id} — Consulter la ressource. Entrée : —. Réponse : 200 NotificationsView. En-têtes : aucun spécifique.

- POST /notifications/{id}/retry — Retry. Entrée : Action. Réponse : 202 NotificationsView. En-têtes : If-Match Idempotency-Key.

- GET /notification-policies — Lister les ressources visibles. Entrée : —. Réponse : 200 NotificationPoliciesPage. En-têtes : aucun spécifique.

- GET /notification-policies/{id} — Consulter la ressource. Entrée : —. Réponse : 200 NotificationPoliciesView. En-têtes : aucun spécifique.

- POST /notification-policies — Créer une ressource. Entrée : NotificationPoliciesCreate. Réponse : 201 NotificationPoliciesView. En-têtes : Idempotency-Key.

- POST /notification-policies/{id}/submit — Submit. Entrée : Action. Réponse : 200 NotificationPoliciesView. En-têtes : If-Match Idempotency-Key.

- POST /notification-policies/{id}/approve — Approve. Entrée : Action. Réponse : 200 NotificationPoliciesView. En-têtes : If-Match Idempotency-Key.

- POST /notification-policies/{id}/reject — Reject. Entrée : Action. Réponse : 200 NotificationPoliciesView. En-têtes : If-Match Idempotency-Key.

### Intégrations

- GET /integration/messages — Lister les ressources visibles. Entrée : —. Réponse : 200 IntegrationMessagesPage. En-têtes : aucun spécifique.

- GET /integration/messages/{id} — Consulter la ressource. Entrée : —. Réponse : 200 IntegrationMessagesView. En-têtes : aucun spécifique.

- POST /integration/messages/{id}/reprocess — Reprocess. Entrée : Action. Réponse : 202 IntegrationMessagesView. En-têtes : If-Match Idempotency-Key.

- POST /integration/settlement-events — Confirmation de règlement simulée. Entrée : Event. Réponse : 202 Resource. En-têtes : Idempotency-Key.

- POST /integration/receipt-events — Encaissement simulé. Entrée : Event. Réponse : 202 Resource. En-têtes : Idempotency-Key.

### Rapprochement

- GET /reconciliation-batches — Lister les ressources visibles. Entrée : —. Réponse : 200 ReconciliationBatchesPage. En-têtes : aucun spécifique.

- GET /reconciliation-batches/{id} — Consulter la ressource. Entrée : —. Réponse : 200 ReconciliationBatchesView. En-têtes : aucun spécifique.

- POST /reconciliation-batches — Créer une ressource. Entrée : ReconciliationBatchesCreate. Réponse : 201 ReconciliationBatchesView. En-têtes : Idempotency-Key.

- POST /reconciliation-batches/{id}/run — Run. Entrée : Action. Réponse : 202 ReconciliationBatchesView. En-têtes : If-Match Idempotency-Key.

- POST /reconciliation-batches/{id}/decisions — Decisions. Entrée : Decision. Réponse : 200 ReconciliationBatchesView. En-têtes : If-Match Idempotency-Key.

### Reporting

- GET /reports — Lister les ressources visibles. Entrée : —. Réponse : 200 ReportsPage. En-têtes : aucun spécifique.

- GET /reports/{id} — Consulter la ressource. Entrée : —. Réponse : 200 ReportsView. En-têtes : aucun spécifique.

- POST /reports — Créer une ressource. Entrée : ReportsCreate. Réponse : 201 ReportsView. En-têtes : Idempotency-Key.

- GET /dashboard — Agrégats du périmètre autorisé. Entrée : —. Réponse : 200 Dashboard. En-têtes : aucun spécifique.

## 13. Exemples de messages

Création de dossier : {"kind": "EXPORT", "amount": "1000000.00", "currency": "EUR", "dueDate": "2027-03-31", "partyId": "00000000-0000-4000-8000-000000000001"}

Erreur : {"title": "Conflit réglementaire", "status": 422, "code": "RULE_CONFLICT", "correlationId": "demo-001"}

## 14. Décisions ouvertes

Consolider les DTO de simulation, retrait, allocation, pièces, exécution et reporting ; ajouter contrats de consultation des preuves réglementaires, filtres métier et suivi des jobs. Les routes de création liées au dossier doivent vérifier la concordance des identifiants de chemin et de corps. Les règles de modification de brouillon et les habilitations fines seront spécifiées avant développement. Le YAML est syntaxiquement relu mais non validé par un validateur OpenAPI ni exécuté contre un serveur.
