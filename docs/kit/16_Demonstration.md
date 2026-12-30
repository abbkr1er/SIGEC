# SIGEC — Guide de démonstration institutionnelle à la BEAC

**Version 1.0 | 26 décembre 2026 | Projet précontractuel — simulation uniquement**

## 01. Positionnement et objectif

Le SIGEC est une proposition précontractuelle indépendante. Le POC doit démontrer la faisabilité d'un circuit de change intégré, et non une homologation, une conformité juridique attestée ou une connexion réelle à la BEAC. Afficher sur chaque écran et support « SIMULATION — DONNÉES FICTIVES ».
Décision recherchée : obtenir un interlocuteur institutionnel, un atelier de cadrage métier et SI, puis un accord écrit sur le périmètre d'une expérimentation. Ne pas solliciter de données réelles avant autorisation et accord de sécurité.
Public : direction générale, responsables des changes, directions nationales, DSI, sécurité, conformité, juridique et achats. Adapter le niveau technique sans modifier les preuves présentées.

## 02. Préparation et responsabilités

J-7 : confirmer participants, durée, salle, accès réseau, langue, autorisation de projection et modalités de partage. Désigner un présentateur, un opérateur et un observateur chargé des décisions. Si une seule personne intervient, préparer les changements de profil à l'avance.
J-2 : exécuter la recette P0 applicable, vérifier les anomalies S1/S2, la restauration, le certificat TLS, les comptes MFA, les droits et les simulateurs. Capturer les preuves sur la version effectivement testée. Préparer une vidéo locale sans secrets ni données réelles.
J-1 : répéter avec chronomètre, figer le commit et les images, vérifier le jeu demo.json et les dates d'effet. Sauvegarder hors serveur. Ne pas modifier les règles ou le code après répétition sans refaire les tests concernés.
H-30 : vérifier réseau principal et secours, alimentation, projection, horloge, sessions séparées, notifications Mailpit et tableau de bord. Désactiver notifications personnelles et masquer les secrets. Utiliser un accès nominatif temporaire si les invités manipulent le POC.

## 03. Déroulé chronométré — 45 minutes

00–04 : contexte, limites et objectif de décision. 04–08 : tableau de bord régional et vues nationales. 08–13 : domiciliation et validation bancaire. 13–19 : rapatriements, rétrocessions et rapprochement. 19–26 : simulation et gouvernance réglementaire. 26–30 : alertes, audit, notifications et isolation. 30–33 : interfaces simulées et architecture. 33–35 : proposition de cadrage. 35–45 : questions et décisions.
En cas de retard, supprimer les parcours secondaires, jamais les contrôles essentiels. Garder les dix minutes d'échange. Pour une séance de 30 minutes : 3 minutes contexte, 3 tableau de bord, 8 parcours financier, 7 réglementation, 4 sécurité/intégration, 5 échanges.

## 04. Profils et navigation

Utiliser les identifiants du document 13. Pour la banque tchadienne : demo-td-01-bank_maker et demo-td-01-bank_checker. Les profils centraux et nationaux sont ceux du fichier demo.json ; vérifier leur provisionnement effectif avant la séance. Aucun mot de passe ne doit figurer dans le guide ou les captures.
Ouvrir des profils de navigateur séparés pour le Maker bancaire, le Checker bancaire, le superviseur national, le superviseur régional, le Maker réglementaire, le Checker réglementaire et l'auditeur. Ne pas partager de session ou de jeton. L'administrateur technique ne valide pas une règle métier.
Montrer la portée banque, pays et région. Tester l'accès à un dossier d'une autre banque avec un compte bancaire : refus sans divulgation du contenu. Les vues régionales doivent respecter les habilitations définies.

## 05. Parcours principal EXP-001

Précondition : dossier absent ou brouillon dédié à la séance, règle fictive DEMO-RETRO V1 active, date métier dans sa période de validité. Banque DEMO-TD-01, exportation 1 000 000 EUR, contre-valeur indicative 655 957 000 XAF.
Le Maker crée le dossier, joint un justificatif synthétique si disponible, puis soumet. Le Checker distinct examine et valide. Montrer la référence, l'état, l'identité des acteurs et l'événement d'audit. Ne pas prétendre qu'une validation bancaire vaut autorisation réglementaire réelle.
Enregistrer deux encaissements simulés de 600 000 et 400 000 EUR. Vérifier le solde de rapatriement après chacun : 400 000 puis zéro. Au taux fictif de 70 %, les obligations sont 420 000 et 280 000 EUR, soit 700 000 EUR au total. La part non rétrocédée est 300 000 EUR.
Confirmer les versements par le simulateur de règlement, rapprocher les références et vérifier l'absence de double affectation. Le dossier n'est clôturé que si toutes les conditions de workflow sont satisfaites. Rejouer un message identique : aucune seconde écriture financière. Montrer les preuves et le tableau de bord actualisé.

## 06. Démonstration du moteur réglementaire

Ouvrir DEMO-RETRO V1 (70 %) et V2 brouillon (80 %, date d'effet 1er janvier 2027 dans le jeu de données). Afficher la référence juridique explicitement fictive, la portée, l'assiette et la date d'effet. Simuler sur 1 000 000 EUR : 700 000 contre 800 000 EUR, écart 100 000 EUR (65 595 700 XAF).
Soumettre V2 avec motif. Vérifier l'événement d'audit et la notification de soumission dans Mailpit. Tenter une auto-approbation avec le Maker : refus. Le Checker distinct examine le digest et approuve. Avant la date d'effet, V2 reste programmée et V1 demeure applicable.
Pour montrer l'activation, utiliser uniquement une horloge de test isolée et autorisée ou une capture issue d'un test vérifié ; ne pas modifier l'horloge système ni antidater une règle active. Sur une nouvelle opération éligible postérieure à la date d'effet, vérifier V2 et le résultat de 800 000 EUR. Le dossier EXP-001 historique conserve V1 et ses résultats.
Expliquer que les taux, délais, seuils, conditions et exemptions pris en charge sont configurables ; une nouvelle catégorie de processus peut nécessiter du développement. Toute règle réelle doit être validée par les autorités compétentes.

## 07. Contrôles, audit et notifications

Afficher les alertes EXP-002 (retard fictif), TRF-001 (12 000 EUR sans justificatif, blocage), IMP-001 (50 000 USD, revue) et FX-001 (25 000 EUR, revue quota) si les fonctionnalités ont passé la recette. Ne pas inventer un seuil réglementaire réel.
Dans le journal d'audit, filtrer par référence et montrer acteur, date, action, motif, avant/après et corrélation. Expliquer le caractère append-only pour les rôles applicatifs et les limites face aux administrateurs privilégiés. L'échec d'écriture de l'audit doit annuler la mutation métier ; montrer le rapport de test plutôt que provoquer une panne en séance.
Dans Mailpit, montrer le message de soumission et d'approbation, le destinataire fictif et la référence. Préciser que l'acceptation SMTP ne garantit pas la réception finale. Aucun email réel ne doit être envoyé. Présenter la reprise Outbox à partir d'une preuve de test.

## 08. Interopérabilité et architecture

Présenter Angular, Spring Boot modulaire, PostgreSQL, Keycloak et Docker Compose. Le Droplet DigitalOcean est un environnement de démonstration, pas une recommandation définitive d'hébergement de données institutionnelles.
Montrer un échange simulé avec un CBS, une douane, un système central ou un règlement : référence de corrélation, statut, validation du schéma, idempotence et rapprochement. Les contrats OpenAPI sont des propositions et ne correspondent pas nécessairement aux interfaces réelles.
Proposer un atelier DSI : inventaire des systèmes, protocoles, identifiants, référentiels maîtres, sécurité réseau, fréquence, volumétrie, reprise, responsabilités et homologation. Aucune connexion à un SI réel sans accord écrit.

## 09. Arguments et objections

Pourquoi un nouvel outil ? Réponse : le POC illustre une orchestration et une visibilité transversale ; une cartographie des applications existantes doit déterminer les recouvrements et la valeur ajoutée.
La conformité est-elle garantie ? Non. Les règles de démonstration sont fictives ; le corpus juridique, les interprétations et les cas limites doivent être validés par les experts habilités.
Le cloud est-il acceptable ? Le POC ne contient aucune donnée réelle. Le lieu d'hébergement final, la souveraineté, les accès et les exigences de continuité relèvent de la BEAC.
Comment éviter la dépendance fournisseur ? Proposer standards ouverts, documentation, export des données, réversibilité, transfert de compétences et éventuellement séquestre du code selon contrat. La licence, les droits de propriété et les conditions de maintenance restent à négocier.
Combien cela coûte-t-il ? Présenter le business case comme hypothèses, puis proposer une estimation après cadrage des interfaces, volumes, SLA et exigences de sécurité. Ne promettre ni économie chiffrée ni délai ferme sans validation.
Le système est-il prêt ? Distinguer démonstration, pilote, préproduction et production. Présenter uniquement les résultats de tests réellement exécutés.

## 10. Plan de secours et décision Go/No-Go

GO uniquement si les parcours P0 applicables sont validés, aucune anomalie S1/S2 ouverte, les comptes et droits testés, les données fictives vérifiées, la sauvegarde et la restauration éprouvées et les preuves disponibles. Le responsable de séance consigne la décision.
Si Internet est indisponible : utiliser une vidéo locale ou des captures datées et identifiées comme telles. Si l'application échoue : noter l'erreur, ne pas contourner les droits, ne pas modifier la base en direct. Basculer après deux minutes de diagnostic maximum.
Si un calcul, l'audit ou l'isolation échoue : arrêter le parcours concerné, expliquer la limite et proposer un retest. Ne pas présenter une capture comme un résultat en direct. Si une donnée réelle ou un secret apparaît : arrêter la projection, isoler l'environnement et appliquer le plan d'incident.
Après séance : révoquer les accès temporaires, préserver les journaux et preuves, restaurer un environnement de démonstration par une procédure autorisée qui conserve les traces requises.

## 11. Conclusion et engagement institutionnel

Formulation proposée : « Nous souhaitons valider avec vos équipes la pertinence de cette approche, identifier les interfaces et les règles prioritaires, puis convenir d'un périmètre de pilote encadré. »
Demander un sponsor métier, un référent DSI, un référent réglementation/sécurité, un atelier de cadrage et une date de restitution. Proposer une note de cadrage, un accord de confidentialité si nécessaire, une matrice des responsabilités et des critères de succès du pilote.
Dans les 48 heures suivant la réunion, transmettre un compte rendu pour validation : participants, démonstrations réellement effectuées, limites, questions, décisions, responsables et échéances. Ne pas qualifier un intérêt verbal d'engagement contractuel.
Préserver la propriété intellectuelle : partager la documentation institutionnelle et les preuves nécessaires, sans communiquer le dépôt privé, les secrets ou le code source en l'absence d'accord. Respecter les procédures d'achat et de contractualisation.

## 12. Fiche de recette et preuves

Pour chaque étape, enregistrer : identifiant de scénario, version/commit, environnement, date métier, acteur, résultat attendu, résultat observé, statut (NON EXÉCUTÉ / RÉUSSI / ÉCHEC / NON APPLICABLE justifié), référence de preuve et anomalie éventuelle.
Preuves minimales : tableau de bord régional, dossier EXP-001 validé, deux encaissements, obligations de 420 000 et 280 000 EUR, rapprochement, simulation V2, refus auto-approbation, approbation distincte, historique V1, audit, notification et refus inter-banque. Ajouter la preuve de rejeu idempotent.
Les fichiers complémentaires sont des modèles de préparation et de collecte, non des preuves d'exécution. Les documents 12 à 15 restent les référentiels de recette, données, backlog et développement. La précision décimale proposée par ADR-0002 (montants NUMERIC(24,8), taux NUMERIC(30,12)) doit être vérifiée par les tests DB-02 et de contrat avant implémentation métier.
