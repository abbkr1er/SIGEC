# Organisation de l'interface

Le shell SIG-012 répartit la session, la navigation et les traductions dans `core`, les états communs dans `shared` et les pages de structure dans `layouts`. Les fonctions métier iront dans `features`.

`ShellSessionSource` est le point de raccordement des capacités calculées côté serveur. Il fournit le profil, l'institution, le pays et `allowedSections`. La navigation et les routes de section croisent le profil avec cette liste ; le profil seul n'ouvre aucune section. En l'absence d'adaptateur de capacités, la source par défaut échoue et le shell affiche l'état d'erreur avec un bouton de nouvel essai.

SIG-013 ajoute le flux OIDC Code + PKCE S256 dans `core/oidc-session.ts`. Le fichier public `/assets/oidc.json` définit l'issuer et le client pour le poste local ; il doit être remplacé par les URL HTTPS et redirections exactes lors d'un déploiement. Le vérificateur PKCE, `state` et `nonce` résident temporairement dans `sessionStorage` pendant la redirection ; les jetons restent uniquement en mémoire, expirent au bout de cinq minutes au maximum et sont effacés à la déconnexion. Le client vérifie les claims avant usage ; seule l'API vérifie la signature et les droits effectifs. Aucun renouvellement silencieux ni brouillon sensible en stockage navigateur n'est ajouté.

Les routes de section sont des emplacements vides. Aucun contrôle du navigateur ne remplace les autorisations serveur de chaque futur endpoint. SIG-014 devra raccorder l'identité OIDC à la personne, aux habilitations et au périmètre côté serveur, puis fournir `ShellSessionSource`. Tant que ce raccordement n'existe pas, une connexion OIDC réussie ne débloque aucune section. Les modules métier ajouteront leurs propres routes et contrôles.

La mention « Démonstration — données fictives » reste affichée dans le shell. Les textes français et anglais sont dans `src/assets/i18n`. Exécuter `npm run test:shell` pour la navigation, PKCE et la parité des dictionnaires, puis `npm run build`.
