# SIGEC — Document 13 : Référentiel et jeux de données fictives

**Version 1.0 | 26 décembre 2026 | Projet pour validation**

## 01. Objet et limites

Les données sont des fixtures de conception, non des données réglementaires officielles. Les identifiants, banques, personnes et opérations sont fictifs. Les codes pays et devises sont des référentiels réels. Aucun logo, compte bancaire réel, secret ou adresse de messagerie délivrable ne doit être inclus. Les fichiers JSON ne sont pas des payloads OpenAPI prêts à envoyer : un adaptateur doit les transformer en commandes métier.

## 02. Profils et horloge

demo : scénario narratif stable, date de référence 26 décembre 2026. test : base isolée par suite, horloge injectée et transactions indépendantes. performance : génération déterministe de 10 000 dossiers, sans réutiliser les données de recette. La date de référence doit être paramétrable ; ne pas modifier les dates historiques pour faire réussir un test. En production, désactiver tous les chargeurs et simulateurs.

## 03. Référentiels géographiques

CM : Cameroun; CF : République centrafricaine; CG : Congo; GA : Gabon; GQ : Guinée équatoriale; TD : Tchad. Deux banques fictives par pays, codes DEMO-XX-01 et DEMO-XX-02. Les directions nationales et le siège sont des périmètres à provisionner via le service d’administration. Les agences, calendriers et jours fériés devront être ajoutés par les fixtures métier ; aucun calendrier officiel n’est présumé.

## 04. Devises et précision

EUR et USD : deux décimales d’affichage ; XAF : zéro. EUR/XAF 655,957 ; USD/XAF 600,000 (hypothèse de démonstration). Les valeurs JSON sont des chaînes décimales, jamais des flottants. Selon ADR-0002, les montants fictifs respectent NUMERIC(24,8) et les taux fictifs NUMERIC(30,12). Arrondi explicite à la frontière de paiement selon une règle versionnée, conservation de la précision intermédiaire.

## 05. Identités et habilitations

36 profils synthétiques : 24 agents bancaires, 6 contrôleurs nationaux et 6 profils centraux/techniques. Les personnes Maker et Checker sont distinctes. Les identifiants UUID sont déterministes ; les subjects OIDC réels seront récupérés après création Keycloak. Les adresses example.invalid ne sont pas délivrables. Générer les mots de passe hors dépôt, imposer MFA et utiliser Mailpit privé. Ne pas attribuer de droits par simple présence dans le JSON.

## 06. Réglementation simulée

DEMO-RETRO V1 : 70 %, applicable dans le scénario de 2026. V2 : 80 %, proposée pour le 1er janvier 2027, initialement DRAFT. Délais fictifs : 90 jours calendaires, avec convention de départ et de report à spécifier. Les règles sont à créer, simuler, soumettre et approuver via le service réglementaire. Aucun chargement SQL direct d’une version active ni d’une décision d’approbation. Tester conflit, exemption, absence de règle et date frontière.

## 07. Domiciliation et transferts

EXP-001 : export de 1 000 000 EUR, DEMO-TD-01. IMP-001 : import de 50 000 USD, DEMO-CM-01, contrôle manuel. EXP-002 : export de 80 000 EUR, DEMO-GA-01, sans encaissement ; fixer une échéance passée dans le test. TRF-001 : transfert de 12 000 EUR, DEMO-CG-01, sans justificatif ; résultat bloquant selon règle fictive. Créer les parties et documents synthétiques via les services, puis soumettre et valider avec les rôles appropriés.

## 08. Rapatriement et rétrocession

EXP-001 : encaissement 600 000 EUR le 10 décembre puis 400 000 EUR le 20 décembre. Solde à rapatrier : 400 000 puis zéro. À 70 %, obligations de rétrocession 420 000 et 280 000 EUR ; total 700 000 EUR. Simuler les versements et leur rapprochement séparément : une obligation calculée n’est pas un versement confirmé. À 80 %, simulation 800 000 EUR, écart 100 000 EUR, sans modification rétroactive. Contre-valeur brute de l’export : 655 957 000 XAF.

## 09. Allocation et conformité

FX-001 : demande de 25 000 EUR, DEMO-CF-01, en revue. Préparer un quota fictif de 30 000 EUR, réserver 25 000 puis tenter une seconde réservation de 10 000 : blocage attendu. Libérer la réservation après rejet. Les alertes sont produites par les contrôles, pas insérées comme preuves préfabriquées. Tester retard, justificatif absent, dépassement de quota et résolution motivée.

## 10. Simulateurs et rapprochement

simulateurs.json contient deux messages CBS, un doublon identique et un doublon contradictoire, une déclaration douanière et une confirmation de règlement. Le rejeu identique ne doit pas créer un deuxième encaissement ; le rejeu contradictoire doit être rejeté ou mis en quarantaine. Rapprocher par référence, devise et montant ; ne pas rapprocher automatiquement une différence non autorisée. Les formats sont internes au POC, non ceux de la BEAC.

## 11. Chargement et ordre des dépendances

1. Créer une base jetable et appliquer Flyway. 2. Exécuter seed_reference.sql uniquement avant ouverture du service. 3. Provisionner IAM et périmètres. 4. Charger taux et règles via commandes métier. 5. Créer parties, dossiers, obligations, pièces et messages. 6. Exécuter validations avec personnes distinctes. 7. Contrôler audit et Outbox. Le SQL ne couvre que pays, devises et banques ; les autres fixtures nécessitent un chargeur applicatif à développer. Les valeurs BANK et ACTIVE sont proposées et doivent correspondre aux enums définitifs.

## 12. Réinitialisation et conservation

Interdire TRUNCATE ou DELETE sur audit, décisions et historiques. Pour rejouer une démonstration, créer une nouvelle session logique ou une nouvelle base jetable après export sécurisé des preuves de la précédente. Toute action de reset doit être autorisée, motivée et auditée ; conserver les traces hors de la base réinitialisée. Ne jamais réinitialiser une base de production. Le garde-fou de nom de base du SQL est complémentaire, non une garantie de sécurité.

## 13. Tests et génération de charge

mapping_tests.json référence les 128 scénarios du document 12 ; les fixtures spécifiques non encore définies restent à implémenter. Le générateur Python produit des dossiers JSONL déterministes, sans connexion à une base. Commande : python generate_performance.py --output performance.jsonl --count 10000. Le fichier ne contient que des entrées de dossiers, pas les états métier ni les pièces. Le chargeur doit créer les dépendances, vérifier les erreurs et mesurer le temps de chargement séparément des tests de performance.

## 14. Critères de recette et décisions ouvertes

Vérifier unicité des identifiants, existence des références, séparation des personnes, somme des encaissements et rétrocessions, absence de données réelles, absence de secrets, blocage hors périmètre et reproductibilité. Les tests doivent produire des preuves horodatées et les versions des fixtures. À confirmer : enums, mapping OpenAPI, calendrier, validation de précision décimale de bout en bout, politiques de reset et droits de provisionnement. Aucun test PostgreSQL ou applicatif n’a été exécuté.
