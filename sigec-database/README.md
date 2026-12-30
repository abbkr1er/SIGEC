# Données et schéma

Les migrations Flyway exécutables ont un emplacement unique : `sigec-backend/src/main/resources/db/migration`.

SIG-007 ajoute V001 (schémas, tables, clés et index du document 06) et V002 (contraintes techniques, protection complémentaire des preuves et privilèges SQL). Le test `FlywayMigrationTest` lance PostgreSQL 18.7 jetable avec Testcontainers, applique V001 puis V002 et vérifie Flyway, les types numériques, les privilèges et les refus d'écriture.

Le compte de migration doit pouvoir créer les rôles PostgreSQL `sigec_runtime` et `sigec_audit_reader` ; ces rôles sont `NOLOGIN`. Un compte applicatif distinct pourra recevoir le rôle runtime lors de son provisionnement. Il ne possède ni DDL, ni DELETE, ni TRUNCATE ; les écritures sur les référentiels, habilitations et règles réglementaires ne sont pas accordées. Le rôle de lecture audit est séparé. Les mots de passe et les comptes de connexion restent hors Git.

RLS, cohérence institutionnelle complète, transitions réglementaires et services applicatifs ne sont pas fournis par ces migrations. Les données fictives seront chargées séparément, jamais dans V001/V002. Ne pas activer l'API sur ces seules protections.
