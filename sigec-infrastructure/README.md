# Infrastructure locale — SIG-005

Le `compose.yaml` à la racine démarre quatre services privés : PostgreSQL métier, PostgreSQL IAM, Keycloak et Mailpit. Les trois réseaux sont internes à Docker et aucun service ne publie de port sur l'hôte. Cette étape vérifie le socle de dépendances ; elle ne crée ni realm, ni schéma métier, ni image backend/frontend. Le proxy Nginx et l'accès navigateur seront ajoutés avec la configuration applicative.

## Préparer les secrets locaux

Créer trois fichiers distincts dans `.secrets/`, un mot de passe aléatoire par fichier. Ce répertoire est ignoré par Git. Sous PowerShell :

```powershell
New-Item -ItemType Directory -Force .secrets | Out-Null
foreach ($name in 'postgres-password', 'keycloak-db-password', 'keycloak-admin-password') {
    [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)) |
        Set-Content -NoNewline -Encoding ascii ".secrets/$name"
}
```

Sous Linux, créer le dossier avec `umask 077` puis utiliser `openssl rand -hex 32` pour chaque fichier. Restreindre les permissions de ces fichiers à l'utilisateur qui lance Compose. Ne pas copier leurs valeurs dans `.env`, les logs ou une commande de diagnostic partagée. `.env.example` ne contient que les versions d'images par défaut.

## Démarrer et contrôler

Depuis la racine du dépôt, avec un moteur Docker disponible :

```text
docker compose config --quiet
docker compose up -d --wait
docker compose ps
docker compose exec -T postgres pg_isready -U sigec_owner -d sigec
docker compose exec -T keycloak-db pg_isready -U keycloak_owner -d keycloak
```

`docker compose ps` doit indiquer `healthy` pour les quatre services. Mailpit conserve les messages uniquement pendant la vie du conteneur ; aucun relais SMTP externe n'est configuré. Pour arrêter sans supprimer les données : `docker compose stop`. Ne pas utiliser `down -v` sur des volumes à conserver.

Les images sont fixées par version et digest dans le Compose. Le mode `start` de Keycloak utilise un hostname HTTP interne pour ce réseau local isolé ; une exposition navigateur demandera une adresse HTTPS stable et un proxy configuré séparément.
