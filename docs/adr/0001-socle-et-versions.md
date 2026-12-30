# ADR-0001 — Socle et versions du POC SIGEC

- Ticket : SIG-001
- Date : 2026-12-29
- Statut : accepté le 2026-12-29 ; corrections Angular 22.3.2 et TypeScript 6.0.3 acceptées le 2026-12-30 ; qualification technique à réaliser dans SIG-003
- Références internes : `docs/kit/02_Cahier_technique.md` (TEC-010 et TEC-011), `docs/kit/03_Architecture.md`, `docs/kit/04_Arborescence.md`

## Contexte

Le POC exige un backend Java 21 en monolithe Spring Modulith, un frontend Angular, PostgreSQL et Keycloak. Les documents du kit ne qualifient aucune version précise. Le dépôt ne contient encore aucun build ni code applicatif. Les valeurs ci-dessous sont des cibles de création pour SIG-003, et non des versions déjà installées ou testées ensemble.

## Décision retenue

| Composant | Version cible | Justification et preuve documentaire |
| --- | --- | --- |
| JDK | 21 LTS | Exigence SIGEC ; [Spring Boot 4.2 accepte Java 21](https://docs.spring.io/spring-boot/system-requirements.html). |
| Spring Boot | 4.2.0 | Version stable publiée ; [documentation des versions](https://docs.spring.io/spring-boot/3.5/index.html) et [prérequis Maven/Java](https://docs.spring.io/spring-boot/system-requirements.html). |
| Spring Modulith | 2.2.0 | [BOM officiel 2.2.0](https://docs.spring.io/spring-modulith/reference/index.html) ; l'[annonce de sortie](https://spring.io/blog/2026/11/19/spring-modulith-2-2-ga-2-1-3-and-2-0-10-released/) précise que la version est construite avec Spring Boot 4.2. La page de compatibilité présente encore une ancienne matrice : qualification par compilation et `ApplicationModules.verify()` requise. |
| Angular Core, CLI, Build, Material | 22.3.2, même version pour les quatre | Série Angular 22 active ; [compatibilité Angular](https://angular.dev/reference/versions) et [versions CLI](https://www.npmjs.com/package/%40angular/cli?activeTab=versions), [Build](https://www.npmjs.com/package/%40angular/build?activeTab=versions) et [Material](https://www.npmjs.com/package/%40angular/material?activeTab=versions). La version 22.3.3 initialement retenue n'était pas publiée pour CLI et Build. |
| Node.js | 24.24.0 LTS | [Version publiée](https://nodejs.org/en/blog/release/v24.24.0) et acceptée par Angular 22. |
| TypeScript | 6.0.3 | Angular 22 impose `>=6.0.0 <6.1.0` selon sa [matrice](https://angular.dev/reference/versions). `typescript@6.0.0` renvoie 404 sur npm ; `6.0.3` est publié et validé par le propriétaire. |
| PostgreSQL | 18.7 | Branche encore supportée, avec correctifs cumulés ; [politique et versions PostgreSQL](https://www.postgresql.org/support/versioning/). |
| Keycloak | 26.8.4 | [Distribution stable annoncée](https://www.keycloak.org/downloads) ; [JDK 21 pris en charge](https://www.keycloak.org/server/supported-configurations). Keycloak reste un service OIDC distinct du backend. |

Le backend conservera un seul artefact Maven et des modules par package `com.sigec`. Les montants restent en `BigDecimal`. Aucun paramètre réglementaire ne sera codé en dur. Le backend impose la séparation maker-checker, l'audit atomique et l'outbox exigés par la V1.1.

## Alternatives examinées

- Spring Boot 3.5 / Spring Modulith 1.4 : [couple explicitement documenté](https://docs.spring.io/spring-modulith/reference/appendix.html), mais plus ancien. Repli si le couple 4.2 / 2.2 échoue à la qualification.
- PostgreSQL 19 : branche récente ; PostgreSQL 18 dispose de davantage de recul pour le POC.
- Node.js 26 : accepté par Angular 22, mais Node.js 24 est déjà LTS et suffit au projet.

## Conditions de validation

1. Les versions de cette ADR ont été validées par le propriétaire du projet. Le package Java `com.sigec` reste provisoire jusqu'à sa qualification dans SIG-003.
2. Dans SIG-003, verrouiller les versions Maven, le Maven Wrapper, `package-lock.json` et les images de conteneurs par digest après qualification. Conserver les fichiers de verrouillage dans Git.
3. Exécuter la compilation backend/frontend, `ApplicationModules.verify()` et les tests de démarrage avec PostgreSQL et Keycloak ; documenter les résultats. Aucun de ces tests n'a encore été exécuté.
4. Vérifier les licences, le SBOM et les vulnérabilités avant de déclarer SIG-001 terminé.

La validation de cette ADR lève le prérequis décisionnel de SIG-002 et SIG-003. La précision `NUMERIC(24,8)` relève de SIG-002 et ne devient pas définitive par cette ADR.
