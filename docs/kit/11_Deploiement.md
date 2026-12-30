# SIGEC — Infrastructure, installation et déploiement

Version 1.0 | 26 décembre 2026 | Projet pour validation

## 01. Périmètre et prérequis

INF-001 — Démonstrateur précontractuel, données synthétiques uniquement. Aucun raccordement réel BEAC, aucun règlement réel. Le propriétaire contrôle le compte cloud, le domaine et le dépôt privé. Désigner un exploitant et un suppléant ; MFA sur cloud et Git, alertes de facturation. Préparer un domaine poc.example.com (à remplacer), une clé SSH et des images applicatives validées. Les commandes supposent Ubuntu 24.04 et un compte sudo. Ne pas exécuter aveuglément en production.
INF-002 — Les fichiers Compose, images Java/Angular, migrations de sécurité V002, configuration IAM et scripts de restauration doivent être développés avant ouverture du service. Ce guide est un runbook de référence, pas une installation déjà réalisée.

## 02. Dimensionnement et budget

INF-010 — 4 vCPU, 8 Go RAM, 160 Go SSD : cible initiale. Réserver environ 2 Go pour OS/cache, 2 Go backend, 1,5 Go Keycloak, 1,5 Go PostgreSQL et 1 Go pour edge, simulateurs et SMTP. Ajuster JVM et connexions après mesure ; monitoring lourd sur hôte séparé si nécessaire. Cible 20 utilisateurs simultanés, 10 000 dossiers, p95 inférieur à 2 s sur lectures simples.
INF-011 — Budget de planification non tarifaire : calcul 48–80 USD/mois, sauvegarde externe 5–20, domaine 1–3 (annualisé), registre/monitoring 0–20. Total indicatif 54–123 USD/mois hors taxes et trafic excédentaire. Vérifier le devis réel avant achat. Arrêter les ressources inutilisées ne supprime pas nécessairement leur facturation.

## 03. Topologie et flux

INF-020 — Un Droplet, trois réseaux Docker : edge, app, data. Nginx seul publie 80/443. Le frontend statique est servi par Nginx ; API et Keycloak sur app ; PostgreSQL sur data. Backend et Keycloak rejoignent data. Mailpit et simulateurs sur réseau privé dédié ou app avec restrictions. Aucun port DB, SMTP, métriques ou console d'administration publié. Les réseaux Docker ne remplacent pas les contrôles applicatifs.
```text
Internet -> Cloud Firewall -> Nginx :443
                             |-> Angular (statique)
                             |-> API Spring Boot :8080
                             |-> Keycloak :8080 (OIDC)
API -> PostgreSQL :5432 / stockage prive
API -> Mailpit :1025 / simulateurs prives
Ops -> SSH restreint -> maintenance locale
Backup -> stockage externe chiffre
```
INF-021 — Préférer deux noms DNS : poc.example.com et auth.poc.example.com. Issuer OIDC public stable ; résolution interne et TLS valides. Bloquer console et API admin Keycloak au proxy public ; accès de maintenance via tunnel SSH ou VPN. Vérifier les chemins nécessaires selon la version retenue.

## 04. Création du Droplet et SSH

INF-030 — Choisir région après analyse de latence et résidence ; aucun transfert de données réelles. Activer MFA, clé SSH, pare-feu cloud et alertes. Autoriser TCP 22 uniquement depuis IP de maintenance, TCP 80/443 publics. Conserver accès console de secours. Première connexion root, créer le compte exploitant puis copier la clé publique autorisée.
```bash
adduser sigecops
usermod -aG sudo sigecops
install -d -m 700 -o sigecops -g sigecops /home/sigecops/.ssh
install -m 600 -o sigecops -g sigecops \
  /root/.ssh/authorized_keys /home/sigecops/.ssh/authorized_keys
```
Tester une deuxième connexion sigecops et sudo avant de désactiver root. Créer /etc/ssh/sshd_config.d/00-sigec.conf avec PermitRootLogin no, PasswordAuthentication no, KbdInteractiveAuthentication no. Vérifier la configuration effective avec sshd -T ; ne fermer la session initiale qu'après validation.
```bash
sudo sshd -t && sudo systemctl reload ssh
sudo apt update && sudo apt upgrade -y
sudo timedatectl set-timezone UTC
sudo apt install -y ufw unattended-upgrades ca-certificates curl git
sudo ufw default deny incoming
sudo ufw allow from IP_ADMIN to any port 22 proto tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable
sudo ufw status verbose
```
Remplacer IP_ADMIN avant exécution. Vérifier les ports depuis un autre réseau ; Docker peut contourner certains filtres UFW.

## 05. Installation Docker

INF-040 — Utiliser le dépôt officiel Docker, pas un script distant exécuté directement. Vérifier la provenance et la version des paquets. Le groupe docker équivaut à des privilèges root ; privilégier sudo pour les opérations.
```bash
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
  -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
. /etc/os-release
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $VERSION_CODENAME stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io \
  docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
sudo docker version
sudo docker compose version
```
Configurer rotation des logs Docker (json-file max-size 10m, max-file 3) dans daemon.json après sauvegarde de la configuration existante. Redémarrer Docker en fenêtre de maintenance.

## 06. Dépôt, versions et secrets

INF-050 — Dépôt privé, clé de déploiement en lecture seule, images par digest immuable, lockfiles et SBOM. Ne jamais utiliser latest. Enregistrer versions Java 21, Spring Boot, Angular, PostgreSQL, Keycloak et Nginx dans ADR de compatibilité. Le build se fait en CI, non sur le serveur.
```bash
sudo install -d -m 0750 -o sigecops -g sigecops /opt/sigec
sudo install -d -m 0700 /etc/sigec/secrets
sudo install -d -m 0700 /var/backups/sigec
```
Cloner le dépôt privé après vérification de la clé hôte Git. Les secrets sont injectés par fichiers protégés, avec droits adaptés à l'UID du service ; les variables non sensibles résident dans .env. Les secrets Compose locaux ne sont pas un coffre chiffré. Aucun secret dans Git, logs, images ou frontend. Séparer secrets DB runtime, migration, IAM, SMTP et backup. Les images doivent explicitement supporter la lecture des fichiers secrets.

## 07. PostgreSQL et migrations

INF-060 — Instance PostgreSQL privée, volume persistant, bases distinctes sigec et keycloak, comptes distincts. Le propriétaire/migrateur applique Flyway V001 puis V002 et suivantes ; runtime sans DDL ni superuser. RLS et protections audit doivent être testées avant exposition. Ne pas utiliser le compte postgres pour l'application. Configurer limites de connexions et pool Hikari ; éviter de publier 5432.
```bash
sudo docker compose exec -T postgres pg_isready
sudo docker compose run --rm migrate
sudo docker compose logs --tail=100 migrate
```
Le service migrate reste à implémenter ; il doit sortir avec code 0 uniquement après validation Flyway. Un échec bloque le déploiement. Ne pas activer clean ni modifier une migration appliquée. Les seeds fictifs sont exécutés séparément sous profil demo, avec audit et sans suppression des preuves.

## 08. Keycloak et accès

INF-070 — Utiliser mode production start, pas start-dev. Configurer hostname HTTPS public, proxy headers xforwarded uniquement derrière proxy de confiance, DB dédiée, health privé. Créer realm sigec-poc, client Angular public Authorization Code + PKCE S256, redirect URIs et web origins exactes. Désactiver implicit et direct access grants. Configurer audience API, MFA, rôles et périmètres selon document 10. Durée token 5 min, inactivité 15 min, session max 8 h, propositions à valider.
INF-071 — Bootstrap admin temporaire, rotation puis suppression des accès initiaux selon procédure de la version retenue. Console et endpoints admin privés. Tester connexion, déconnexion, révocation, mauvais issuer/audience et identité stable pour Maker-Checker. Aucun compte partagé ni adresse réelle de démonstration.

## 09. DNS, Nginx et TLS

INF-080 — Créer enregistrements A vers IP du Droplet ; AAAA seulement si IPv6 configuré et filtré. Vérifier DNS. Bootstrap Nginx HTTP avec webroot ACME ; aucun accès applicatif avant TLS. Certbot sur hôte, volume webroot partagé et certificats montés en lecture seule dans Nginx. Les chemins de certificats et le fichier Nginx doivent être préparés avant démarrage HTTPS.
```bash
sudo apt install -y certbot
sudo certbot certonly --webroot -w /var/www/acme \
  -d poc.example.com -d auth.poc.example.com
sudo certbot renew --dry-run
sudo docker compose exec nginx nginx -t
sudo docker compose exec nginx nginx -s reload
```
Configurer renouvellement automatique et hook de reload après succès ; surveiller expiration. HTTP redirige vers HTTPS sauf challenge ACME. TLS 1.2/1.3, HSTS après validation, CSP testée, nosniff, frame-ancestors none. Nginx doit transmettre Host et X-Forwarded-Proto corrects, écraser les en-têtes de confiance fournis par le client, limiter requêtes et upload à 10 Mo. Route /api/ vers backend sans supprimer le préfixe attendu. Angular fallback index.html uniquement pour routes UI. Pas de cache pour réponses sensibles.

## 10. Orchestration et mise en ligne

INF-090 — Le compose.yaml racine est la source de vérité. Services attendus : nginx, backend, postgres, keycloak, migrate, mailpit, simulateurs. Frontend compilé dans image Nginx ou artefact statique versionné. Définir healthchecks, limites mémoire, restart unless-stopped pour services durables, volumes persistants et utilisateur non-root lorsque possible. Aucun privileged ni socket Docker monté. Les services internes ne publient pas de ports.
```bash
cd /opt/sigec
sudo docker compose config --quiet
sudo docker compose pull
sudo docker compose up -d postgres
sudo docker compose run --rm migrate
sudo docker compose up -d --wait
sudo docker compose ps
sudo docker compose logs --tail=100 backend
curl -fsS https://poc.example.com/
curl -fsS https://auth.poc.example.com/realms/sigec-poc/.well-known/openid-configuration
```
Adapter noms et commandes aux fichiers effectivement générés. Le healthcheck ne remplace pas un test métier. Ne pas ouvrir le POC avant réussite des contrôles de sécurité et restauration.

## 11. SMTP et simulateurs

INF-100 — Mailpit écoute 1025 pour SMTP et 8025 pour interface web, sans publication publique. Consultation via tunnel SSH vers un port loopback explicitement autorisé si nécessaire. Utiliser adresses example.invalid, interdire relais externe. Tester soumission, approbation, rejet, activation, retrait et panne SMTP. Vérifier outbox atomique, reprise, état ACCEPTED_SMTP et alerte indépendante. Aucun email réel.
INF-101 — Simulateurs CBS, banque centrale, douanes, règlement : endpoints privés, données fictives, succès, timeout, doublon, erreur et réponse tardive. Bloquer egress vers systèmes réels. Aucun appel réseau externe dans une transaction financière.

## 12. CI/CD et rollback

INF-110 — Pipeline : checkout, Maven verify, npm ci/lint/build/tests, Testcontainers, contrôle Spring Modulith, validation OpenAPI, scans secrets/SCA/SAST/images, SBOM, publication par digest. Déploiement uniquement après approbation manuelle, environnement protégé et identité dédiée. Pas de secrets en arguments de commande ni logs. Conserver manifeste de release, digests, version Flyway, résultats et approbateur.
INF-111 — Avant release : sauvegarde vérifiée, espace disque, fenêtre, compatibilité migrations, état outbox. Déployer puis smoke tests et contrôle audit. Rollback vers image précédente uniquement si schéma compatible ; sinon correctif forward ou restauration coordonnée avec acceptation de perte de données. Ne jamais exécuter docker compose down -v sur un environnement persistant.

## 13. Sauvegarde et restauration

INF-120 — Sauvegarder quotidiennement bases sigec et keycloak, rôles nécessaires, documents, configuration et manifeste de release. Mettre les écritures en pause pour garantir cohérence DB/documents ou utiliser mécanisme de snapshot coordonné validé. Chiffrer avant transfert hors serveur ; clés séparées, rétention proposée 7 quotidiennes et 4 hebdomadaires, à valider. Snapshot seul insuffisant.
```bash
# Exemple de dump, sous compte de sauvegarde autorise
umask 077
sudo docker compose exec -T postgres \
  pg_dump -U sigec_backup -Fc sigec > sigec.dump
pg_restore --list sigec.dump > sigec.manifest
sha256sum sigec.dump > sigec.sha256
```
Le compte et son authentification doivent être provisionnés ; ne pas mettre de mot de passe dans la commande. Utiliser un répertoire privé et chiffrer immédiatement. Répéter pour IAM et documents ; transférer vers stockage externe avec vérification de checksum. Ne pas laisser de dumps clairs sur disque.
INF-121 — Restaurer dans environnement isolé, mêmes versions, rôles et volumes neufs. Vérifier checksum, déchiffrer, pg_restore --exit-on-error vers base vide, restaurer documents et IAM, démarrer application sans envoi externe. Vérifier dossiers, versions de règles, audit, outbox, comptes et accès. Mesurer RPO 24 h et RTO 4 h indicatifs. Tester avant démonstration ; documenter écarts.

## 14. Supervision et exploitation

INF-130 — Actuator health minimal ; métriques privées. Surveiller CPU, RAM, disque, latence, erreurs 5xx, pool DB, certificat, sauvegardes, outbox et échecs d'authentification. Seuils initiaux : disque 80 %, RAM 85 % pendant 10 min, certificat moins de 14 jours, sauvegarde absente 26 h, outbox obligatoire bloquée 15 min. Ajuster après mesure. Alerte indépendante de Mailpit.
```bash
sudo docker compose ps
sudo docker stats --no-stream
sudo journalctl -u docker --since today
sudo ss -lntup
df -h
free -h
```
Logs structurés UTC, correlationId, rotation, aucun token ni secret. Journaliser changements cloud, IAM, déploiements et migrations. En cas d'incident isoler accès, préserver preuves, révoquer secrets compromis, restaurer et documenter. Ne pas effacer audit lors du reset démo.

## 15. Recette opérationnelle

INF-140 — Critères bloquants : DNS/TLS valide ; seuls ports autorisés visibles ; IAM MFA et isolation institutionnelle ; V002 et privilèges DB vérifiés ; Maker-Checker distinct ; audit/outbox atomiques ; SMTP panne/reprise ; simulation réglementaire sans redéploiement ; restauration chronométrée ; scans sans critique exploitable ; aucune donnée réelle. Tester 20 utilisateurs et 10 000 dossiers ; mesurer p95, erreurs et saturation. Enregistrer preuve, date, version, responsable et résultat pour chaque contrôle.
INF-141 — Avant présentation, vérifier accès des comptes fictifs, scénario export, certificats, sauvegarde, disponibilité et plan de secours local. Ne pas annoncer une homologation ou une disponibilité garantie.

## 16. Transition institutionnelle

INF-150 — Le Droplet unique est un point de défaillance. Production : hébergement et résidence validés par BEAC, segmentation, WAF/LB, IAM fédéré, PKI/mTLS, secrets centralisés, PostgreSQL HA, sauvegardes immuables, SIEM, PRA, tests de charge et homologation. Les exigences RPO/RTO, rétention et capacité sont à contractualiser. Migrer par environnement pilote puis préproduction, données autorisées, tests de contrats réels, recette et bascule contrôlée. Aucun raccordement avant accord institutionnel.
INF-151 — Décisions ouvertes : région cloud, domaine, versions/digests, budget réel, stockage externe, outil de chiffrement, politique egress, fournisseur SMTP institutionnel, CI et responsabilités. Ce document ne fournit pas un compose exécutable complet : les images, migrations et configurations restent à produire et tester.
