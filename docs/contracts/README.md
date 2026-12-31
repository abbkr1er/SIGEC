# Contrats communs — SIG-006

Les composants communs du backend suivent le document 08 et ADR-0002 :

- `CorrelationIdFilter` accepte un `X-Correlation-ID` sûr (1 à 64 caractères alphanumériques, point, `_` ou `-`) ou crée un UUID. L'identifiant est renvoyé dans la réponse et inclus dans les erreurs.
- `ApiProblemHandler` produit `application/problem+json` avec `type`, `title`, `status`, `detail`, `instance`, `code` et `correlationId`. Les détails de validation restent génériques ; une entrée décimale hors contrat utilise `INVALID_DECIMAL`.
- `PageQuery` valide `page >= 0`, `1 <= size <= 100`, un champ de tri autorisé et un ordre `asc` ou `desc`. Il ajoute `id,asc` comme critère de stabilité. `PageResult` expose `items`, `page`, `size` et `total`.
- `DecimalValues` refuse les nombres JSON et n'accepte que les chaînes décimales exactes : montant non négatif jusqu'à 16 chiffres entiers et 8 décimales, écart signé aux mêmes bornes, taux strictement positif jusqu'à 18 chiffres entiers et 12 décimales. Aucun arrondi n'est effectué. `jsonString` conserve une sortie en chaîne.

Les contrôleurs métiers futurs doivent utiliser ces composants à l'entrée et à la sortie. Les routes `contract-probe` n'existent que dans les tests ; ce ticket n'ouvre aucune API métier. Les règles de devise, d'arrondi versionné, d'autorisation et de persistance seront intégrées par leurs tickets dédiés.

SIG-010 ajoute l'erreur `503 AUDIT_UNAVAILABLE` lorsque l'écriture de l'audit obligatoire échoue. Le détail SQL n'est jamais renvoyé au client ; la transaction est annulée avant la réponse. La route de test correspondante reste réservée aux tests.

SIG-011 applique le même principe à l'outbox obligatoire : `503 OUTBOX_UNAVAILABLE` et rollback intégral. Le résultat SMTP ultérieur ne modifie pas la réponse de la commande métier.

SIG-014 ajoute `GET /api/v1/me/capabilities` décrit dans `identity.openapi.yaml`. Un Bearer JWT valide ne suffit pas : le serveur relit la personne, le compte, les rôles, les permissions, leurs dates et le périmètre actif à chaque requête API. Sans lecteur IAM configuré ou en cas de révocation, l'accès est refusé. La réponse `200` n'est pas mise en cache et n'expose que l'identifiant stable de personne, le profil affiché, le périmètre et les sections explicitement ouvertes.
