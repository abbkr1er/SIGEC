# SIGEC — Document 06 : Modèle logique et physique de données
Version 1.0 | Projet pour validation | 26 décembre 2026
Références : documents 01 V1.1 et 02–05 V1.0. Données fictives uniquement.
## 1. Décisions de modélisation
PostgreSQL 18.7 selon ADR-0001. UUID techniques générés par gen_random_uuid(), codes métier uniques selon le périmètre. Toutes les tables principales ont id et created_at. Les dates métier sont distinctes des instants UTC. Selon ADR-0002, les montants et écarts monétaires utilisent NUMERIC(24,8), les taux de change NUMERIC(30,12) ; la précision, la capacité, la devise et la règle d’arrondi sont contrôlées par le service métier avant écriture. Les montants d’écart peuvent être signés. Les contraintes de non-négativité ne constituent pas des seuils réglementaires.
Le MLD utilise des références UUID entre modules, sans partage d’entités JPA. Les suppressions physiques des données historiques sont interdites à l’application. Les références polymorphes object_type/object_id sont vérifiées via les API propriétaires, avec contrôle de périmètre ; elles ne disposent pas de FK universelle. Les identifiants de preuve restent stables.
## 2. Dictionnaire logique et physique
Chaque ligne précise le nom SQL, le type, l’obligation et la référence. Les clés primaires et created_at sont communes et ne sont pas répétées. Les FK sont restrictives. Les contraintes composées figurent après chaque table. Le DDL joint est une première migration de conception, non validée sur une instance PostgreSQL.

### Schéma ref
#### ref.country — Pays
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | char(2) | Oui ; unique |
| name | text | Oui |
| active | boolean | Oui |

#### ref.currency — Devise
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | char(3) | Oui ; unique |
| name | text | Oui |
| minor_units | integer | Oui |
| active | boolean | Oui |

#### ref.exchange_rate — TauxChange
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| base_id | UUID → ref.currency | Oui |
| quote_id | UUID → ref.currency | Oui |
| reference_date | date | Oui |
| rate | numeric(30,12) | Oui |
| source | text | Oui |
| status | text | Oui |

#### ref.calendar — Calendrier
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| name | text | Oui |
| timezone | text | Oui |
| version | integer | Oui |
| effective_from | date | Oui |
| effective_to | date | Non |

#### ref.calendar_day — JourCalendrier
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| calendar_id | UUID → ref.calendar | Oui |
| day | date | Oui |
| kind | text | Oui |
| label | text | Non |

Unicité composée : calendar_id,day.

### Schéma org
#### org.institution — Institution
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui ; unique |
| name | text | Oui |
| kind | text | Oui |
| status | text | Oui |
| country_id | UUID → ref.country | Non |

#### org.branch — Agence
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| code | text | Oui |
| name | text | Oui |
| status | text | Oui |

Unicité composée : institution_id,code.

### Schéma access
#### access.person — Personne
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| display_name | text | Oui |
| status | text | Oui |

#### access.account — Compte
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| person_id | UUID → access.person | Non |
| issuer | text | Oui |
| subject | text | Oui |
| kind | text | Oui |
| status | text | Oui |

Unicité composée : issuer,subject.

#### access.role — Role
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui ; unique |
| label | text | Oui |
| status | text | Oui |

#### access.permission — Permission
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui ; unique |
| action | text | Oui |
| resource | text | Oui |

#### access.role_permission — RolePermission
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| role_id | UUID → access.role | Oui |
| permission_id | UUID → access.permission | Oui |
| valid_from | timestamptz | Oui |
| valid_to | timestamptz | Non |

#### access.scope — Perimetre
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| kind | text | Oui |
| country_id | UUID → ref.country | Non |
| institution_id | UUID → org.institution | Non |
| mandate | text | Non |

#### access.grant_record — Habilitation
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| account_id | UUID → access.account | Oui |
| role_id | UUID → access.role | Oui |
| scope_id | UUID → access.scope | Oui |
| valid_from | timestamptz | Oui |
| valid_to | timestamptz | Non |
| status | text | Oui |
| reason | text | Oui |

### Schéma reg
#### reg.legal_text — TexteReglementaire
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| authority | text | Oui |
| reference | text | Oui |
| article | text | Non |
| published_on | date | Non |
| source | text | Oui |
| digest | char(64) | Oui |

#### reg.rule — Regle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui ; unique |
| family | text | Oui |
| description | text | Oui |
| result_type | text | Oui |

#### reg.rule_version — VersionRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| rule_id | UUID → reg.rule | Oui |
| version | integer | Oui |
| status | text | Oui |
| effective_from | date | Oui |
| effective_to | date | Non |
| priority | integer | Oui |
| digest | char(64) | Oui |
| dsl | jsonb | Oui |
| dsl_version | text | Oui |

Unicité composée : rule_id,version.

#### reg.legal_reference — ReferenceJuridique
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → reg.rule_version | Oui |
| text_id | UUID → reg.legal_text | Oui |
| article | text | Oui |
| scope | text | Non |
| comment | text | Non |

#### reg.parameter — ParametreRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → reg.rule_version | Oui |
| name | text | Oui |
| kind | text | Oui |
| unit | text | Non |
| value | jsonb | Oui |

Unicité composée : version_id,name.

#### reg.condition — ConditionRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → reg.rule_version | Oui |
| expression | jsonb | Oui |
| position | integer | Oui |
| group_code | text | Non |

#### reg.exemption — ExemptionRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → reg.rule_version | Oui |
| expression | jsonb | Oui |
| effect | jsonb | Oui |
| priority | integer | Oui |

#### reg.rule_scope — PorteeRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → reg.rule_version | Oui |
| country_id | UUID → ref.country | Non |
| institution_id | UUID → org.institution | Non |
| institution_kind | text | Non |
| operation_kind | text | Non |
| currency_id | UUID → ref.currency | Non |
| category | text | Non |

#### reg.change_request — DemandeChangement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → reg.rule_version | Oui |
| action | text | Oui |
| status | text | Oui |
| reason | text | Oui |
| submitted_digest | char(64) | Oui |
| effective_on | date | Oui |
| maker_id | UUID → access.person | Oui |

#### reg.simulation — SimulationRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| request_id | UUID → reg.change_request | Oui |
| context | jsonb | Oui |
| result | jsonb | Oui |
| tested_digest | char(64) | Oui |
| status | text | Oui |

#### reg.decision — DecisionRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| request_id | UUID → reg.change_request | Oui ; unique |
| checker_id | UUID → access.person | Oui |
| decision | text | Oui |
| reason | text | Oui |
| digest | char(64) | Oui |
| decided_at | timestamptz | Oui |

#### reg.activation — ActivationRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| request_id | UUID → reg.change_request | Oui |
| scheduled_at | timestamptz | Oui |
| activated_at | timestamptz | Non |
| status | text | Oui |
| error | text | Non |

#### reg.execution — ExecutionRegle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| object_type | text | Oui |
| object_id | uuid | Oui |
| reference_date | date | Oui |
| inputs | jsonb | Oui |
| result | jsonb | Oui |
| rounding | text | Oui |
| engine_version | text | Oui |
| correlation_id | uuid | Oui |

#### reg.executed_version — VersionExecutee
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| execution_id | UUID → reg.execution | Oui |
| version_id | UUID → reg.rule_version | Oui |
| position | integer | Oui |
| result | jsonb | Oui |
| digest | char(64) | Oui |

Unicité composée : execution_id,position.

### Schéma dom
#### dom.party — Partie
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| reference | text | Oui |
| kind | text | Oui |
| name | text | Oui |
| country_id | UUID → ref.country | Oui |

Unicité composée : institution_id,reference.

#### dom.domiciliation — Domiciliation
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| reference | text | Oui |
| direction | text | Oui |
| currency_id | UUID → ref.currency | Oui |
| amount | numeric(24,8) | Oui |
| status | text | Oui |
| client_id | UUID → dom.party | Oui |
| lock_version | integer | Oui |

Unicité composée : institution_id,reference.

#### dom.domiciliation_version — VersionDomiciliation
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| domiciliation_id | UUID → dom.domiciliation | Oui |
| version | integer | Oui |
| contract_ref | text | Non |
| invoice_ref | text | Non |
| amount | numeric(24,8) | Oui |
| due_date | date | Non |
| contract_date | date | Non |

Unicité composée : domiciliation_id,version.

### Schéma transfer
#### transfer.transfer_request — Transfert
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| reference | text | Oui |
| domiciliation_id | UUID → dom.domiciliation | Non |
| sender_id | UUID → dom.party | Oui |
| beneficiary_id | UUID → dom.party | Oui |
| destination_id | UUID → ref.country | Oui |
| currency_id | UUID → ref.currency | Oui |
| amount | numeric(24,8) | Oui |
| reason | text | Oui |
| status | text | Oui |
| lock_version | integer | Oui |

Unicité composée : institution_id,reference.

#### transfer.execution — ExecutionTransfert
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| transfer_id | UUID → transfer.transfer_request | Oui |
| external_ref | text | Oui |
| amount | numeric(24,8) | Oui |
| currency_id | UUID → ref.currency | Oui |
| value_date | date | Oui |
| settlement_status | text | Oui |

Unicité composée : transfer_id,external_ref.

### Schéma rep
#### rep.obligation — ObligationRapatriement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| domiciliation_id | UUID → dom.domiciliation | Oui |
| amount | numeric(24,8) | Oui |
| currency_id | UUID → ref.currency | Oui |
| due_date | date | Oui |
| status | text | Oui |
| execution_id | UUID → reg.execution | Oui |
| lock_version | integer | Oui |

#### rep.receipt — Encaissement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| external_ref | text | Oui |
| value_date | date | Oui |
| declared_on | date | Oui |
| amount | numeric(24,8) | Oui |
| currency_id | UUID → ref.currency | Oui |
| status | text | Oui |

Unicité composée : institution_id,external_ref.

#### rep.receipt_allocation — AffectationRecette
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| obligation_id | UUID → rep.obligation | Oui |
| receipt_id | UUID → rep.receipt | Oui ; unique |
| amount | numeric(24,8) | Oui |
| allocated_on | date | Oui |
| status | text | Oui |

### Schéma retro
#### retro.obligation — ObligationRetrocession
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| receipt_allocation_id | UUID → rep.receipt_allocation | Oui |
| eligible_amount | numeric(24,8) | Oui |
| amount | numeric(24,8) | Oui |
| currency_id | UUID → ref.currency | Oui |
| due_date | date | Oui |
| execution_id | UUID → reg.execution | Oui |
| status | text | Oui |
| lock_version | integer | Oui |

#### retro.payment — VersementRetrocession
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| reference | text | Oui |
| amount | numeric(24,8) | Oui |
| currency_id | UUID → ref.currency | Oui |
| value_date | date | Oui |
| settlement_status | text | Oui |

Unicité composée : institution_id,reference.

#### retro.payment_allocation — AffectationVersement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| obligation_id | UUID → retro.obligation | Oui |
| payment_id | UUID → retro.payment | Oui |
| amount | numeric(24,8) | Oui |
| allocated_on | date | Oui |
| status | text | Oui |

### Schéma fx
#### fx.request — DemandeAllocation
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| institution_id | UUID → org.institution | Oui |
| reference | text | Oui |
| currency_id | UUID → ref.currency | Oui |
| amount | numeric(24,8) | Oui |
| reason | text | Oui |
| due_date | date | Non |
| status | text | Oui |
| lock_version | integer | Oui |

Unicité composée : institution_id,reference.

#### fx.decision — DecisionAllocation
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| request_id | UUID → fx.request | Oui |
| amount | numeric(24,8) | Oui |
| reason | text | Oui |
| decided_at | timestamptz | Oui |
| actor_id | UUID → access.person | Oui |
| version | integer | Oui |
| status | text | Oui |

Unicité composée : request_id,version.

#### fx.quota — Quota
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| scope_id | UUID → access.scope | Oui |
| currency_id | UUID → ref.currency | Oui |
| period_from | date | Oui |
| period_to | date | Oui |
| ceiling | numeric(24,8) | Oui |
| version_id | UUID → reg.rule_version | Oui |

#### fx.reservation — ReservationQuota
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| decision_id | UUID → fx.decision | Oui |
| quota_id | UUID → fx.quota | Oui |
| amount | numeric(24,8) | Oui |
| status | text | Oui |

#### fx.confirmation — ConfirmationAllocation
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| decision_id | UUID → fx.decision | Oui |
| external_ref | text | Oui |
| amount | numeric(24,8) | Oui |
| value_date | date | Oui |
| status | text | Oui |

Unicité composée : decision_id,external_ref.

### Schéma workflow
#### workflow.instance — InstanceWorkflow
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| object_type | text | Oui |
| object_id | uuid | Oui |
| circuit_version | text | Oui |
| status | text | Oui |
| institution_id | UUID → org.institution | Oui |

#### workflow.task — TacheWorkflow
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| instance_id | UUID → workflow.instance | Oui |
| step | text | Oui |
| role_id | UUID → access.role | Oui |
| assignee_id | UUID → access.account | Non |
| status | text | Oui |
| due_at | timestamptz | Non |

#### workflow.decision — DecisionWorkflow
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| task_id | UUID → workflow.task | Oui |
| actor_id | UUID → access.person | Oui |
| decided_at | timestamptz | Oui |
| previous_state | text | Oui |
| next_state | text | Oui |
| reason | text | Oui |

### Schéma compliance
#### compliance.control — Controle
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| object_type | text | Oui |
| object_id | uuid | Oui |
| institution_id | UUID → org.institution | Oui |
| result | jsonb | Oui |
| execution_id | UUID → reg.execution | Oui |

#### compliance.alert — Alerte
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| control_id | UUID → compliance.control | Oui |
| kind | text | Oui |
| severity | text | Oui |
| status | text | Oui |
| owner_id | UUID → access.account | Non |
| dedup_key | text | Oui |

#### compliance.alert_history — HistoriqueAlerte
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| alert_id | UUID → compliance.alert | Oui |
| action | text | Oui |
| actor_id | UUID → access.account | Oui |
| reason | text | Oui |

### Schéma doc
#### doc.document — Document
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| kind | text | Oui |
| institution_id | UUID → org.institution | Oui |
| classification | text | Oui |
| status | text | Oui |

#### doc.document_version — VersionDocument
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| document_id | UUID → doc.document | Oui |
| version | integer | Oui |
| digest | char(64) | Oui |
| size_bytes | bigint | Oui |
| mime | text | Oui |
| storage_key | text | Oui |
| scan_status | text | Oui |

Unicité composée : document_id,version.

#### doc.document_link — LienDocument
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| version_id | UUID → doc.document_version | Oui |
| object_type | text | Oui |
| object_id | uuid | Oui |
| object_version | text | Oui |
| purpose | text | Oui |

### Schéma audit
#### audit.anchor — AncrageAudit
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| period_from | timestamptz | Oui |
| period_to | timestamptz | Oui |
| digest | char(64) | Oui |
| location | text | Oui |
| verification_status | text | Oui |

#### audit.event — EvenementAudit
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| actor_id | UUID → access.account | Non |
| actor_identity | text | Oui |
| actor_kind | text | Oui |
| role_snapshot | jsonb | Oui |
| institution_id | UUID → org.institution | Non |
| action | text | Oui |
| object_type | text | Oui |
| object_id | uuid | Oui |
| object_version | text | Non |
| result | text | Oui |
| channel | text | Oui |
| reason | text | Non |
| correlation_id | uuid | Oui |
| ticket | text | Non |

#### audit.detail — DetailAudit
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| event_id | UUID → audit.event | Oui |
| field_name | text | Oui |
| before_value | jsonb | Non |
| after_value | jsonb | Non |
| value_type | text | Oui |
| version_ref | text | Non |

### Schéma notify
#### notify.policy — PolitiqueNotification
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| event_type | text | Oui |
| channel | text | Oui |
| scope_id | UUID → access.scope | Non |
| version | integer | Oui |
| status | text | Oui |

#### notify.template — ModeleMessage
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui |
| version | integer | Oui |
| language | text | Oui |
| subject | text | Oui |
| body | text | Oui |

Unicité composée : code,version,language.

#### notify.policy_recipient — DestinatairePolitique
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| policy_id | UUID → notify.policy | Oui |
| role_id | UUID → access.role | Non |
| group_code | text | Non |
| scope_id | UUID → access.scope | Non |
| recipient_type | text | Oui |

#### notify.outbox — EvenementOutbox
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| event_key | text | Oui ; unique |
| event_type | text | Oui |
| object_type | text | Oui |
| object_id | uuid | Oui |
| correlation_id | uuid | Oui |
| payload | jsonb | Oui |
| status | text | Oui |
| available_at | timestamptz | Oui |
| lease_until | timestamptz | Non |
| attempt_count | integer | Oui |

#### notify.notification — Notification
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| outbox_id | UUID → notify.outbox | Oui |
| template_id | UUID → notify.template | Oui |
| logical_key | text | Oui ; unique |
| channel | text | Oui |
| status | text | Oui |
| message_id | text | Oui |

#### notify.recipient — DestinataireNotification
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| notification_id | UUID → notify.notification | Oui |
| account_id | UUID → access.account | Non |
| address | text | Oui |
| recipient_type | text | Oui |
| status | text | Oui |

#### notify.attempt — TentativeEnvoi
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| recipient_id | UUID → notify.recipient | Oui |
| attempt_no | integer | Oui |
| result | text | Oui |
| error | text | Non |
| next_attempt_at | timestamptz | Non |

Unicité composée : recipient_id,attempt_no.

### Schéma integration
#### integration.external_system — SystemeExterne
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui ; unique |
| kind | text | Oui |
| status | text | Oui |
| scope_id | UUID → access.scope | Non |

#### integration.message — MessageIntegration
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| system_id | UUID → integration.external_system | Oui |
| direction | text | Oui |
| idempotency_key | text | Oui |
| digest | char(64) | Oui |
| external_ref | text | Non |
| correlation_id | uuid | Oui |
| status | text | Oui |

Unicité composée : system_id,direction,idempotency_key.

#### integration.reconciliation_batch — LotRapprochement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| system_id | UUID → integration.external_system | Oui |
| period_from | date | Oui |
| period_to | date | Oui |
| status | text | Oui |

#### integration.reconciliation_line — LigneRapprochement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| batch_id | UUID → integration.reconciliation_batch | Oui |
| message_id | UUID → integration.message | Non |
| internal_ref | text | Non |
| external_ref | text | Non |
| amount | numeric(24,8) | Oui |
| currency_id | UUID → ref.currency | Oui |
| difference | numeric(24,8) | Oui |
| status | text | Oui |

#### integration.reconciliation_decision — DecisionRapprochement
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| line_id | UUID → integration.reconciliation_line | Oui |
| actor_id | UUID → access.person | Oui |
| reason | text | Oui |
| result | text | Oui |

### Schéma report
#### report.definition — DefinitionRapport
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| code | text | Oui |
| version | integer | Oui |
| filters | jsonb | Oui |
| format | text | Oui |
| frequency | text | Non |
| scope_id | UUID → access.scope | Oui |

Unicité composée : code,version.

#### report.execution — ExecutionRapport
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| definition_id | UUID → report.definition | Oui |
| period_from | date | Oui |
| period_to | date | Oui |
| reference_date | date | Oui |
| filters | jsonb | Oui |
| actor_id | UUID → access.account | Oui |
| status | text | Oui |
| rate_snapshot | jsonb | Oui |

#### report.export — ExportRapport
| Colonne | Type / référence | Obligatoire |
|---|---|---|
| execution_id | UUID → report.execution | Oui |
| format | text | Oui |
| digest | char(64) | Oui |
| storage_key | text | Oui |
| expires_at | timestamptz | Non |

## 3. Invariants réglementaires et transactions
REG-001 à 015 : le contenu DSL, les paramètres, conditions, exemptions, priorités et portées sont administrables. Les valeurs de réglementation ne sont pas inscrites dans les migrations. Le service valide les types, les bornes techniques, les références juridiques, la présence de portées et la compatibilité des expressions. Il refuse toute expression arbitraire Java/SQL. La publication vérifie les conflits de dates et de portées sous verrou de la règle ; aucune résolution silencieuse d’une ambiguïté. La version approuvée et ses enfants doivent être immuables ; les changements de statut sont des transitions contrôlées, et les suspensions/retraits passent par une nouvelle demande approuvée. Ces protections supplémentaires restent à implémenter dans une migration de durcissement.
REG-005/016 : verrouiller change_request, vérifier le checker habilité dans le périmètre et distinct de la personne maker, comparer l’empreinte canonique du contenu soumis et de la simulation, insérer une décision unique, modifier l’état, insérer audit et outbox, puis commit. La contrainte unique et le trigger initial couvrent une partie de ces contrôles ; l’autorisation et l’intégrité de l’ensemble restent du ressort du service et des futures protections SQL. Une correction après rejet crée une nouvelle soumission. L’activation planifiée revérifie la décision et l’empreinte, est idempotente et journalisée.
## 4. Cohérence financière et concurrence
Verrouiller les agrégats parents dans un ordre déterministe avant toute affectation ; vérifier devise, institution et solde disponible sous verrou. Les sommes d’affectations confirmées ne dépassent ni l’encaissement ni l’obligation ; une recette P0 n’est affectée qu’à une obligation. Les annulations sont des opérations compensatoires auditées. Les obligations de rétrocession ne consomment pas deux fois une même base ; le service verrouille l’affectation et vérifie les bases déjà consommées. Pour les quotas, verrouiller quota et calculer les réservations actives avant insertion. Les contraintes interlignes ne sont pas assurées par un simple CHECK. Les montants positifs des demandes et l’accord inférieur ou égal à la demande sont à valider dans le service. Les versions optimistes sont incrémentées à chaque mutation. Les transactions de règlement restent simulées.
## 5. Audit et notifications
AUD-001 à 004 : chaque mutation métier, configuration, administration, import et traitement automatique écrit audit.event et ses détails avant/après filtrés dans la même transaction. Un échec annule la mutation. Les refus et échecs sont journalisés dans une transaction distincte. Les secrets ne sont jamais journalisés. L’ancrage indépendant utilise audit.anchor_event, association physique supplémentaire permettant de conserver les événements immuables. Les rôles SQL d’exploitation ne doivent pas être propriétaires des tables ; révoquer UPDATE, DELETE, TRUNCATE sur les preuves et séparer le compte Flyway. Les triggers ne protègent pas contre un superutilisateur ; archivage externe et contrôle d’intégrité nécessaires. Les opérations DBA et IAM nécessitent des journaux d’infrastructure corrélés.
NOT-001/002 : les transitions réglementaires obligatoires écrivent notify.outbox dans la même transaction. Le worker prend les événements disponibles via FOR UPDATE SKIP LOCKED, pose un bail, puis envoie hors transaction. Clé logique unique, tentatives historisées, backoff et alerte après épuisement. SMTP peut produire un doublon après crash ; aucun exactly-once promis. Les destinataires et modèles sont versionnés, les événements obligatoires ne sont pas désactivables. SMTP de test uniquement.
## 6. Cloisonnement et droits
Le service dérive institution et périmètre du compte authentifié, jamais du seul corps de requête. Les objets enfants héritent du périmètre via leur parent ; vérifier aussi les liens transversaux. Les FK simples ne garantissent pas l’égalité des institutions : ajouter des FK composites lorsque pertinent et tester les accès interbanques. RLS est un durcissement à concevoir avec contexte transactionnel et pool de connexions ; ne pas prétendre qu’elle est active dans ce DDL. Séparer rôles migration, application, reporting et sauvegarde. Aucune connexion PostgreSQL publique.
## 7. Migrations et index
V001 crée les schémas, tables, FK et premiers index. V002 devra renforcer les contraintes d’immuabilité réglementaire, les droits SQL, la cohérence institutionnelle et les index partiels des états actifs. V003 introduira les données fictives dans un profil de démonstration séparé. Ne jamais modifier une migration appliquée ; ajouter une nouvelle migration. Les index FK sont proposés pour les jointures, les index métier pour les recherches par institution et état, les règles par date et l’outbox par disponibilité. Vérifier EXPLAIN ANALYZE sur des volumes représentatifs avant optimisation. Les sauvegardes et restaurations doivent inclure les preuves et l’outbox ; un reset POC ne doit pas effacer les traces.
## 8. Recette et limites
MPD-01 : migration sur base vierge puis validation Flyway. MPD-02 : auto-approbation via deux comptes d’une même personne refusée. MPD-03 : deux approbations concurrentes, une seule décision. MPD-04 : échec audit/outbox provoque rollback. MPD-05 : modification réglementaire approuvée sans redéploiement, ancien calcul reproductible. MPD-06 : concurrence sur affectations et quotas sans dépassement. MPD-07 : rejeu de message sans double effet, empreinte différente refusée. MPD-08 : accès interinstitution refusé. MPD-09 : panne SMTP et reprise avec tentatives historisées. MPD-10 : restauration et vérification des traces. Tous ces tests restent à exécuter avec Testcontainers.
Le DDL est une base de développement et non un schéma de production certifié. Les contrôles applicatifs, droits, RLS, règles de transition et protections complémentaires doivent être implémentés avant exposition du POC. Les règles et durées réglementaires réelles restent à valider avec la BEAC.
