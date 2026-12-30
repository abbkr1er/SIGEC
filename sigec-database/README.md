# Données et schéma

Les migrations Flyway exécutables ont un emplacement unique : `sigec-backend/src/main/resources/db/migration`.

SIG-007 ajoute V001 (schémas, tables, clés et index du document 06) et V002 (contraintes techniques, protection complémentaire des preuves et privilèges SQL). Le test `FlywayMigrationTest` lance PostgreSQL 18.7 jetable avec Testcontainers, applique V001 puis V002 et vérifie Flyway, les types numériques, les privilèges et les refus d'écriture.

Le compte de migration doit pouvoir créer les rôles PostgreSQL `sigec_runtime` et `sigec_audit_reader` ; ces rôles sont `NOLOGIN`. Un compte applicatif distinct pourra recevoir le rôle runtime lors de son provisionnement. Il ne possède ni DDL, ni DELETE, ni TRUNCATE ; les écritures sur les référentiels, habilitations et règles réglementaires ne sont pas accordées. Le rôle de lecture audit est séparé. Les mots de passe et les comptes de connexion restent hors Git.

SIG-008 ajoute V003 : FK composites entre dossier, partie et transfert, RLS avec refus sans contexte sur les tables bancaires opérationnelles (`org`, `dom`, `transfer`, `rep`, `retro`, `fx`, `workflow`, `compliance`, `doc`) et lecture d'audit limitée à l'institution. Le rôle runtime perd l'accès aux tables globales ou polymorphes qui ne disposent pas encore d'un périmètre vérifiable (`access`, `reg`, `notify`, `integration`, `report`, quota et réservation FX). Un test d'inventaire échoue si une table lisible par ce rôle dans ces schémas n'a pas RLS.

Le service applicatif devra ouvrir une transaction, vérifier l'identité et le périmètre côté serveur, puis exécuter `SET LOCAL sigec.institution_id = '<uuid vérifié>'` avant toute lecture ou écriture. Le paramètre ne doit jamais provenir directement du corps ou d'un en-tête client. Le rôle applicatif reste non propriétaire et sans BYPASSRLS. Sans contexte, les politiques masquent les lignes et bloquent les écritures ; `SET LOCAL` disparaît après commit ou rollback. Le test `InstitutionIsolationTest` vérifie ce comportement sur une même connexion réutilisée.

Les accès nationaux/régionaux, les objets polymorphes, les destinataires de notification, les messages d'intégration et la correspondance entre périmètre IAM et session seront conçus dans leurs tickets applicatifs. Les liens `object_type/object_id` n'ont pas de FK universelle et exigent un contrôle propriétaire. Les données fictives seront chargées séparément, jamais dans les migrations de structure. Ne pas activer l'API sur ces seules protections.
