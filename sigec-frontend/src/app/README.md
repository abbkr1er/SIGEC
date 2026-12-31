# Organisation de l'interface

Le shell SIG-012 répartit la session, la navigation et les traductions dans `core`, les états communs dans `shared` et les pages de structure dans `layouts`. Les fonctions métier iront dans `features`.

`ShellSessionSource` est le point de raccordement d'une future identité authentifiée et de ses capacités calculées côté serveur. Il fournit le profil, l'institution, le pays et `allowedSections`. La navigation et les routes de section croisent le profil avec cette liste ; le profil seul n'ouvre aucune section. En l'absence d'adaptateur de session, la source par défaut échoue et le shell affiche l'état d'erreur avec un bouton de nouvel essai.

Les routes de section sont des emplacements vides. Aucun contrôle du navigateur ne remplace les autorisations serveur de chaque futur endpoint. Les tickets IAM devront fournir la session réelle, la déconnexion et une validation des capacités ; les modules métier ajouteront leurs propres routes et contrôles.

La mention « Démonstration — données fictives » reste affichée dans le shell. Les textes français et anglais sont dans `src/assets/i18n`. Exécuter `npm run test:shell` pour les règles de navigation et la parité des dictionnaires, puis `npm run build`.
