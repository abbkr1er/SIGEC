# ADR-0003 — Outillage du pipeline CI

- Ticket : SIG-004
- Date : 2026-12-30
- Statut : accepté le 2026-12-30, validation humaine explicite pour SIG-004
- Références internes : `docs/kit/10_Securite.md` (SEC-120, ST15), `docs/kit/12_Tests.md` (§ 10)

## Décision

GitHub Actions exécute quatre jobs indépendants sur pull request vers `main` et push sur `main`. Le build Maven utilise Java 21 ; le build Angular utilise Node 24.24.0 et `npm ci`. Trivy scanne séparément les secrets et les dépendances Maven/npm avec un échec bloquant. Les deux jobs Trivy exécutent Maven avant le scan pour remplir leur cache de POM : le premier run a échoué sur une limitation HTTP 429 de Maven Central pendant la résolution par Trivy. `npm audit` complète le contrôle npm. Aucun secret de production ni déploiement n'est utilisé.

| Outil | Révision fixée | Licence annoncée |
| --- | --- | --- |
| [actions/checkout](https://github.com/actions/checkout/releases/tag/v6.0.3) | `df4cb1c069e1874edd31b4311f1884172cec0e10` (v6.0.3) | [MIT](https://github.com/actions/checkout/blob/main/LICENSE) |
| [actions/setup-java](https://github.com/actions/setup-java/releases/tag/v6.0.0) | `dd06d9cba3e5552c54d9f8ea23572deb30010f7c` (v6.0.0) | [MIT](https://github.com/actions/setup-java/blob/main/LICENSE) |
| [actions/setup-node](https://github.com/actions/setup-node/releases/tag/v6.5.0) | `249970729cb0ef3589644e2896645e5dc5ba9c38` (v6.5.0) | [MIT](https://github.com/actions/setup-node/blob/main/LICENSE) |
| [aquasecurity/trivy-action](https://github.com/aquasecurity/trivy-action/releases/tag/v0.36.0) | `ed142fd0673e97e23eac54620cfb913e5ce36c25` (v0.36.0) | [Apache-2.0](https://github.com/aquasecurity/trivy-action/blob/master/LICENSE) |
| [Trivy](https://github.com/aquasecurity/trivy/releases/tag/v0.77.0) | v0.77.0 | [Apache-2.0](https://github.com/aquasecurity/trivy/blob/main/LICENSE) |

Les actions sont fixées par SHA complet et les outils par version. Trivy Action fixe également ses actions internes par SHA dans cette révision. Les bases d'avis de sécurité sont nécessairement actualisées à l'exécution. Mettre à jour ces révisions après revue et vérifier les licences des dépendances applicatives séparément.

## Limites et vérification

Le dépôt GitHub est `abbkr1er/SIGEC`. Le [run CI #3](https://github.com/abbkr1er/SIGEC/actions/runs/52727871172) a réussi ses quatre jobs après préparation du cache Maven. La [règle de `main`](https://github.com/abbkr1er/SIGEC/settings/rules/30898627) est active : PR, quatre checks GitHub Actions, branche à jour et aucun contournement. L'exigence d'une approbation a été retirée temporairement, le projet n'ayant qu'un contributeur ; elle sera réexaminée quand un autre mainteneur participera. La [PR de test #3](https://github.com/abbkr1er/SIGEC/pull/3) a produit un [run](https://github.com/abbkr1er/SIGEC/actions/runs/52771128143) où les quatre checks ont échoué volontairement, chacun marqué « Required » ; GitHub a désactivé le bouton de fusion. Une revue manquait également sur cette PR au moment du test ; ce test ne permet donc pas d'isoler les checks comme unique cause du blocage. La PR #3 a été fermée sans fusion. Les tests frontend, E2E, d'intégration PostgreSQL/Keycloak, SAST, SBOM et images ne sont pas encore disponibles dans le socle.
