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

## Realm OIDC SIG-013

Le fichier `keycloak/sigec-poc-realm.json` crée le realm de démonstration `sigec-poc` au premier démarrage. Il ne contient ni compte ni secret. Le client public `sigec-angular` exige Authorization Code avec PKCE S256 et une redirection exacte vers `http://127.0.0.1:4200/auth/callback`. Le client `sigec-api` est réservé à l'audience des access tokens. Le parcours interactif impose mot de passe puis TOTP ; l'enrôlement TOTP est une action requise par défaut. Les access tokens durent cinq minutes, la session inactive quinze minutes et la session maximale huit heures. L'import Keycloak utilise `IGNORE_EXISTING` : modifier le JSON ne met pas à jour un realm déjà créé.

Pour un essai navigateur sur le poste de développement, utiliser `docker compose -f compose.yaml -f compose.oidc-local.yaml up -d --wait --pull never keycloak`. Ce profil ajoute un réseau de test et publie uniquement `127.0.0.1:8080`, y compris la console d'administration locale ; il ne convient pas à une exposition publique. Le Compose de base conserve ses réseaux internes et aucun port publié. Vérifier la découverte sur `http://127.0.0.1:8080/realms/sigec-poc/.well-known/openid-configuration` et la santé de Keycloak. La configuration HTTPS, le proxy, les redirections de déploiement et les comptes individuels sont des étapes ultérieures.
