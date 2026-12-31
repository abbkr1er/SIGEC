# Organisation de l'interface

Le shell SIG-012 répartit la session, la navigation et les traductions dans `core`, les états communs dans `shared` et les pages de structure dans `layouts`. Les fonctions métier iront dans `features`.

`ShellSessionSource` charge maintenant `/api/v1/me/capabilities` avec l'access token OIDC en mémoire. La réponse fournit l'identifiant stable de personne, le profil, l'institution, le pays et `allowedSections`. La navigation et les routes de section croisent le profil avec cette liste ; le profil seul n'ouvre aucune section. Sans token ou sans lecteur IAM côté backend, le shell affiche l'état d'erreur avec un bouton de nouvel essai. À expiration du token, le shell efface la navigation ; un `401` efface aussi le token local.

SIG-013 ajoute le flux OIDC Code + PKCE S256 dans `core/oidc-session.ts`. Le fichier public `/assets/oidc.json` définit l'issuer et le client pour le poste local ; il doit être remplacé par les URL HTTPS et redirections exactes lors d'un déploiement. Le vérificateur PKCE, `state` et `nonce` résident temporairement dans `sessionStorage` pendant la redirection ; les jetons restent uniquement en mémoire, expirent au bout de cinq minutes au maximum et sont effacés à la déconnexion. Le client vérifie les claims avant usage ; seule l'API vérifie la signature et les droits effectifs. Aucun renouvellement silencieux ni brouillon sensible en stockage navigateur n'est ajouté.

Les routes de section sont des emplacements vides. Aucun contrôle du navigateur ne remplace les autorisations serveur de chaque futur endpoint. SIG-014 raccorde l'identité OIDC à la personne et aux habilitations actives côté serveur ; seuls les comptes et droits fictifs explicitement provisionnés donneront des sections. Les modules métier devront appeler le contrôle de permission et de périmètre pour chaque objet, liste, export et commande.

Le serveur de développement Angular relaie `/api` vers `http://127.0.0.1:8081` via `proxy.conf.json`. Le backend local doit être lancé séparément avec un lecteur IAM en lecture seule ; le proxy et les URL OIDC devront être adaptés au déploiement HTTPS.

La mention « Démonstration — données fictives » reste affichée dans le shell. Les textes français et anglais sont dans `src/assets/i18n`. Exécuter `npm run test:shell` pour la navigation, PKCE et la parité des dictionnaires, puis `npm run build`.
