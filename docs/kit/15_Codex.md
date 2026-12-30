# SIGEC — Guide de développement avec Codex

**Version 1.0 | 26 décembre 2026 | Projet précontractuel**

## 01. Cadre et responsabilités

Le propriétaire du SIGEC valide les décisions, les coûts, les accès et les releases. Codex propose et implémente des changements bornés; il ne valide pas ses propres résultats. Le POC ne traite aucune donnée réelle et ne contacte aucun système institutionnel. Le calendrier de 20 jours est une hypothèse à réestimer après J2 et J9.

## 02. Préparer le poste Windows ou Linux

Sous Windows, privilégier WSL2 Ubuntu pour les commandes Linux et Docker Desktop avec intégration WSL, sous réserve de licence. Sous Linux, installer Git, JDK 21, Docker Engine et Compose. Choisir Node et Angular selon ADR SIG-001. Vérifier git --version, java -version, node --version, npm --version, docker version et docker compose version. Utiliser Maven Wrapper une fois créé. Ne pas installer de dépendances globales non nécessaires. Stocker le dépôt dans le système de fichiers Linux sous WSL.

## 03. Préparer le dépôt privé

Créer un dépôt privé sous un compte contrôlé par le propriétaire. Copier AGENTS.md à la racine et le kit documentaire dans docs/specifications/ sans archives ZIP. Initialiser Git si nécessaire avec git init -b main. Examiner git status et git diff avant chaque commit. Exclure .env, clés, dumps, tokens, node_modules, target et journaux sensibles; conserver .env.example sans secrets. Activer MFA du compte Git, revue et protection de main. Ne jamais pousser vers un dépôt public.

## 04. Configurer les sessions Codex

Ouvrir uniquement le dépôt SIGEC comme espace de travail. Utiliser le mode de permissions le plus restrictif permettant de modifier le dépôt et exécuter les tests locaux. Demander confirmation pour réseau, installation système, accès hors dépôt et commandes destructives. Ne pas activer une autorisation générale. Les noms des réglages et modèles dépendent de la version installée; consulter la documentation officielle et l’aide locale. Aucune configuration de quota ne garantit une durée donnée.

## 05. Instructions permanentes AGENTS.md

Le fichier racine fixe les invariants. Les instructions locales peuvent préciser un module sans affaiblir les exigences globales. Lire AGENTS.md et uniquement les documents référencés par le ticket; consulter les autres sections si une dépendance l’exige. En cas de conflit, arrêter le changement concerné, consigner une ADR et demander validation. SIG-002 doit résoudre NUMERIC(24,6) contre NUMERIC(24,8) avant les migrations définitives.

## 06. Cycle de travail par ticket

Sélectionner un ticket dont les dépendances sont acceptées. Vérifier git status, branche et état des tests. Demander un plan de cinq points maximum, fichiers concernés et risques. Après accord, implémenter un diff minimal, tests compris. Exécuter les tests ciblés puis les contrôles transverses requis. Relire git diff --check et git diff. Consigner preuves, limites et état dans le journal. Ne déclarer DONE qu’après validation humaine.

## 07. Gestion du contexte et reprise

Maintenir docs/progress/STATUS.md avec branche, dernier commit, ticket, décisions, tests exécutés, erreurs, prochaine action. À chaque nouvelle session, demander la lecture de ce fichier, AGENTS.md et du ticket; éviter de recharger les PDF ou tout le dépôt. Ne pas supposer que le contexte conversationnel est conservé. Si une interruption survient, inspecter git status et les modifications existantes avant toute reprise; ne jamais écraser les changements non validés.

## 08. Optimisation de la consommation

Utiliser un ticket par session et les fichiers Markdown/JSON plutôt que les PDF. Demander des réponses courtes et des résumés de logs; conserver les logs complets localement. Exécuter les tests ciblés pendant le développement, puis la suite complète aux jalons. Réserver les modèles ou efforts de raisonnement élevés disponibles aux ADR, sécurité et bugs complexes. Ne pas relancer une génération complète pour un défaut local. Suivre les limites affichées dans le produit; les quotas et réglages peuvent évoluer.

## 09. Git et revue de code

Créer une branche git switch -c feat/SIG-003-monorepo depuis main à jour. Une branche par ticket ou lot explicitement approuvé. Utiliser git status --short, git diff --stat, git diff --check et git diff. Ajouter les fichiers explicitement, puis commit avec identifiant du ticket après revue. Ne pas utiliser git reset --hard, git clean -fd ou force push sans autorisation explicite. La fusion est soumise aux tests CI et à une revue humaine; conserver les tags de release.

## 10. Tests et portes qualité

Backend : ./mvnw verify depuis le module disposant du wrapper; frontend : npm ci puis scripts de build et tests définis dans package.json. Testcontainers nécessite Docker. Exécuter les tests P0 applicables, contrôles d’architecture, scans de secrets et dépendances. Vérifier les 128 scénarios du document 12 selon leur périmètre. Aucun test ignoré ou assertion affaiblie pour obtenir un résultat vert. Documenter commande, code retour et rapport; distinguer non exécuté, échec et succès.

## 11. Contrôles métier et sécurité

Aucun taux réglementaire codé en dur; versions immuables, dates d’effet et preuves d’exécution. Maker et Checker distincts par identité de personne. Audit avant/après dans la transaction; Outbox atomique pour notifications obligatoires. Tester rollback, concurrence, idempotence et isolation interinstitution. BigDecimal et chaînes décimales JSON; pas de double pour les montants. Ne pas exposer secrets, tokens ou pièces sensibles dans les logs. Les données et taux de démonstration restent fictifs.

## 12. Déploiement et validation

Préparer les images épinglées, migrations, sauvegardes, healthchecks et procédure de rollback selon document 11. Exécuter docker compose config en veillant à ne pas publier sa sortie contenant des secrets. Tester localement puis en environnement de recette. Toute création de ressource cloud, publication DNS, ouverture de port ou mise en production requiert accord humain. Ne pas déclarer la BEAC connectée ni le POC homologué. Le Go/No-Go exige tests P0, restauration et absence d’anomalies bloquantes.

## 13. Propriété intellectuelle et dépendances

Conserver le code source et l’historique dans le dépôt privé. Vérifier licences et provenance des dépendances, produire SBOM et notices. Ne pas copier de code tiers sans droit. Ne pas transmettre les documents ou secrets à des services externes non autorisés. Les conditions de licence et de cession à la BEAC relèvent du contrat à négocier; ce guide ne crée aucun droit contractuel.

## 14. Gestion des anomalies

Pour chaque anomalie, reproduire avec données fictives, relever version et corrélation, isoler la cause et écrire un test de régression. Ne pas masquer un échec par un retry illimité. En cas de fuite ou secret exposé, arrêter la publication, révoquer le secret et documenter l’incident. Si une dépendance manque, noter BLOCKED avec action humaine attendue et passer à un ticket indépendant seulement après accord.

## 15. Prompts opérationnels

Le catalogue joint contient un prompt pour chacun des 50 tickets. Les prompts sont des instructions à soumettre, non des tâches exécutées.

### SIG-001

Traiter SIG-001 — Figer ADR et versions (P0). Références : 02,03,04. Dépendances : aucune. Critère : Matrice de compatibilité Java 21, Spring, Angular, PostgreSQL et Keycloak approuvée; dépendances verrouillées. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

### SIG-002

Traiter SIG-002 — Résoudre précision décimale (P0). Références : 02,06,08,12. Dépendances : SIG-001. Critère : ADR NUMERIC(24,8) proposé; SQL, API et tests alignés après validation; aucune perte silencieuse. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

### SIG-003

Traiter SIG-003 — Initialiser monorepo (P0). Références : 04. Dépendances : SIG-001. Critère : Arborescence canonique et AGENTS.md présents; compilation Maven et Angular reproductible. Lire AGENTS.md, docs/progress/STATUS.md si présent et les références du ticket dans docs/specifications/. Vérifier les dépendances et git status. Proposer un plan court avant modification. Après accord, implémenter uniquement ce ticket avec tests; ne pas modifier les contrats ou invariants sans ADR approuvée. Rapporter fichiers, commandes, résultats réels, limites et prochaine action. Ne pas déployer ni pousser sans autorisation.

### Prompt de reprise

Lis AGENTS.md et STATUS.md. Inspecte git status et le diff existant. Résume les changements non validés et les tests réellement exécutés. Propose la prochaine action sans modifier les fichiers.

### Prompt de revue

Relis le diff du ticket contre ses critères et les invariants SIGEC. Recherche les défauts de sécurité, concurrence, précision et couverture. Donne les constats avec fichier et ligne; ne corrige rien avant accord.

## 16. Livrables et limites

Le guide, les 50 prompts JSON et Markdown et le modèle STATUS sont fournis. Aucun code applicatif, test ou déploiement n’est réalisé par ce document. Les options exactes de Codex et les versions d’outils devront être vérifiées dans l’environnement réel.
