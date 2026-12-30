# ADR-0002 — Précision décimale des montants et des taux

- Ticket : SIG-002
- Date : 2026-12-30
- Statut : accepté par le propriétaire du projet le 2026-12-30 ; tests applicatifs et PostgreSQL à exécuter
- Dépendance : ADR-0001 validée le 2026-12-29
- Références internes : `docs/kit/02_Cahier_technique.md` (TEC-030), `docs/kit/06_MPD.md` et `06_SQL/V001__initial_schema.sql`, `docs/kit/08_API.md` et `08_OpenAPI/openapi.yaml`, `docs/kit/12_Tests.md` (DB-02)

## Problème

Avant harmonisation, le MPD et le SQL V001 de conception utilisaient `NUMERIC(24,6)` pour 18 colonnes monétaires. TEC-030, la spécification API et le schéma OpenAPI annonçaient `NUMERIC(24,8)` pour les montants. Le SQL conservait `NUMERIC(30,12)` pour `ref.exchange_rate.rate`, mais OpenAPI réutilisait pour `rate` le motif des montants, limité à huit décimales. Une migration ou un calcul sans contrôle préalable peut modifier une valeur en silence : [PostgreSQL arrondit une valeur lors de l'affectation à un `numeric(p,s)` si son échelle dépasse `s`](https://www.postgresql.org/docs/18/datatype-numeric.html).

## Décision proposée

1. **Montants et écarts monétaires : `NUMERIC(24,8)`** en PostgreSQL, `BigDecimal` en Java et chaîne décimale en JSON. `NUMERIC(24,8)` offre 16 chiffres entiers et huit décimales ; sa valeur positive maximale est `9999999999999999.99999999`. L'ancien `NUMERIC(24,6)` offrait 18 chiffres entiers. La réduction de capacité est acceptée pour le POC ; si les volumes attendus dépassent 16 chiffres entiers, rouvrir l'ADR avant toute migration définitive.
2. **Taux de change : `NUMERIC(30,12)`** pour `ref.exchange_rate.rate`, `BigDecimal` en Java et chaîne décimale en JSON. Les taux restent distincts des montants : 18 chiffres entiers et douze décimales de capacité de stockage. Ne pas abaisser leur précision à huit décimales lors de la génération OpenAPI ou TypeScript.
3. **Aucun arrondi implicite à l'entrée.** L'API et les adaptateurs d'import valident la syntaxe, le signe, l'échelle et la partie entière avant conversion et écriture. Un montant reçu avec plus de huit chiffres fractionnaires ou plus de 16 chiffres entiers est refusé ; un taux reçu avec plus de douze chiffres fractionnaires ou plus de 18 chiffres entiers est refusé. L'API renvoie `400 INVALID_DECIMAL` pour une entrée hors contrat. PostgreSQL seul ne peut garantir ce refus sur une colonne `NUMERIC(24,8)` : la coercition vers l'échelle déclarée intervient avant les contrôles sur la valeur stockée. Les écritures de l'application et des imports doivent donc traverser la même validation.
4. **Arrondi des calculs explicite et traçable.** Les opérations intermédiaires utilisent `BigDecimal`. Une règle versionnée détermine échelle, mode d'arrondi, unité et date d'effet du résultat métier. Le calcul applique cette politique une seule fois au point de décision, puis vérifie la capacité de stockage. Le résultat, le mode d'arrondi et la version de règle sont conservés avec la décision. Aucune règle ou valeur réglementaire BEAC n'est présumée ici.
5. **Écarts signés.** `integration.reconciliation_line.difference` conserve les valeurs négatives ; son contrat API, s'il est exposé, doit avoir un schéma signé distinct. Les autres colonnes non négatives gardent leurs contraintes de non-négativité, qui sont techniques et non réglementaires.

Le texte JSON est strictement décimal, sans notation exponentielle ni passage par `float`/`double`. Le motif OpenAPI proposé pour un montant non négatif est `^[0-9]{1,16}(\.[0-9]{1,8})?$` ; pour un écart signé, `^-?[0-9]{1,16}(\.[0-9]{1,8})?$` ; pour un taux, `^[0-9]{1,18}(\.[0-9]{1,12})?$`, complété par un contrôle serveur `> 0`. Ces motifs contrôlent la forme ; les validations métier contrôlent aussi la devise et la règle effective. [Java `BigDecimal` permet un contrôle explicite de l'arrondi](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/math/BigDecimal.html).

## Alignement documentaire réalisé pour revue

- Documents 02, 03, 06, 07, 08 et 13 : préciser la même représentation par type de valeur. Le document 16 ne présente plus la divergence comme ouverte.
- Document 06 et SQL V001 de conception : les 18 occurrences monétaires sont passées à `numeric(24,8)`, y compris `fx.quota.ceiling` et `integration.reconciliation_line.difference`. `ref.exchange_rate.rate numeric(30,12)` et le signe de `difference` sont conservés. Le SQL du kit reste un modèle ; la migration Flyway exécutable sera créée uniquement dans `sigec-backend/src/main/resources/db/migration` lors de SIG-007.
- Document 08 et `08_OpenAPI/openapi.yaml` : les montants et taux restent des chaînes. `rate` utilise désormais un motif propre autorisant douze décimales ; l'écart signé n'a pas encore de DTO public et nécessitera un schéma distinct s'il est exposé. Vérifier chaque DTO avant de générer les clients.
- Document 12 et son catalogue JSON : DB-02 précise les bornes et les contrôles d'aller-retour. Aucun test existant n'est marqué réussi avant exécution.

## Critères de vérification

| Cas | Résultat attendu |
| --- | --- |
| Montant `9999999999999999.99999999` | Accepté sur le critère de capacité, sous réserve des autres règles métier. |
| Montant `10000000000000000` | Refusé avant écriture : 17 chiffres entiers. |
| Montant `0.123456789` | Refusé avant écriture : neuf décimales. |
| Taux `0.000000000001` | Accepté sur le critère de précision, sous réserve de son statut et de sa date. |
| Taux `0.0000000000001` | Refusé avant écriture : treize décimales. |
| Écart `-0.00000001` | Conservé exactement avec son signe. |
| Aller-retour API → `BigDecimal` → PostgreSQL → API | Même valeur décimale, sans conversion binaire. |
| Résultat calculé exigeant un arrondi | Arrondi uniquement selon la règle versionnée applicable, avec preuve conservée. |

Exécuter les tests avec PostgreSQL réel (Testcontainers) et vérifier la valeur relue après commit. Tester aussi que les entrées rejetées ne produisent ni mutation, ni audit de succès, ni outbox. Aucun de ces tests n'a encore été exécuté.

## Alternatives et risque restant

- Garder `NUMERIC(24,6)` : évite de réduire la partie entière, mais contredit TEC-030 et le contrat API et ne permet pas de conserver huit décimales.
- Choisir `NUMERIC(26,8)` : conserve les 18 chiffres entiers antérieurs et huit décimales, mais élargit le contrat initial du ticket. À préférer si une exigence de volume justifie plus de 16 chiffres entiers.
- Utiliser `NUMERIC` sans échelle : reporte les limites dans tous les chemins applicatifs et complique la vérification du contrat.

Les exemples du kit utilisent des valeurs fictives modestes. Ils ne prouvent pas que 16 chiffres entiers couvrent les futurs besoins institutionnels. Cette capacité doit être confirmée avant usage hors POC.
