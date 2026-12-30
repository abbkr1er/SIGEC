# Instructions SIGEC
Lire les documents numérotés avant modification. Java 21, Spring Boot, Angular, PostgreSQL, Keycloak. Ne jamais utiliser de données réelles ni de secrets dans Git. Respecter frontières métier, BigDecimal, maker-checker, isolation institution et tests. Ne pas inventer de règles BEAC. Signaler hypothèses et tests non exécutés. Un ticket par changement.

## Exigences impératives V1.1
Respecter F09 bis et F11 du document 01 : aucun paramètre réglementaire codé en dur; versions immuables et dates d’effet; maker-checker distinct côté serveur pour tout changement réglementaire; audit exhaustif avant/après et atomique pour les mutations; emails réglementaires obligatoires via outbox et SMTP de test, suivi des échecs. Ne jamais contourner ces contrôles pour accélérer le POC. Tests T13–T16 obligatoires. Les autres documents doivent être alignés sur cette version.

## Structure canonique (document 04 V1.0)
Utiliser sigec-backend, sigec-frontend, sigec-simulators, sigec-database, sigec-infrastructure et sigec-tests. Un seul backend Maven, modules Spring Modulith par package com.sigec. Migrations Flyway uniquement dans sigec-backend/src/main/resources/db/migration. Respecter les frontières et les tests de recette du document 04.

## Discipline de développement (document 15)
Traiter un ticket dont les dépendances sont validées. Lire les références ciblées, proposer un plan, puis tests et diff. Maintenir docs/progress/STATUS.md. Aucun push, déploiement, accès externe ou commande destructive sans accord. Ne jamais déclarer un test réussi sans preuve. Résoudre SIG-002 par ADR avant migrations définitives.
