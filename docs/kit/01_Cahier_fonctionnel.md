# SIGEC — Cahier des charges fonctionnelles détaillé

Version 1.1 | 26 décembre 2026 | Projet pour validation | Initiative privée précontractuelle

## Historique de révision

V1.1 — Ajout du moteur réglementaire F11, audit transversal F09 bis, double validation et notifications réglementaires obligatoires P0. Les exigences nouvelles prévalent sur toute disposition antérieure incompatible.

## 1. Objet et gouvernance

Le SIGEC est une initiative privée précontractuelle de gestion et de supervision des changes. Le POC doit démontrer un parcours de bout en bout sur des données synthétiques, sans exécuter de mouvement de fonds ni prétendre être homologué par la BEAC.

Le propriétaire du produit valide le périmètre, les arbitrages et la recette. Le responsable technique valide la sécurité et la qualité. Les représentants institutionnels, lorsqu'ils seront désignés, valideront les règles et les circuits réels.

Les exigences identifiées P0 constituent le minimum démontrable; P1 sont des enrichissements conditionnés par le temps disponible. Toute modification doit porter un identifiant, un motif, un impact et une décision de validation. Le délai de 20 jours ouvrés est une hypothèse, non une garantie.

Le présent document prévaut pour le périmètre fonctionnel du POC après validation. Les autres documents du kit restent à aligner. Les identifiants F01 à F10 de la version initiale sont conservés comme familles de traçabilité.

## 2. Périmètre et limites

P0 : référentiels, accès et cloisonnement, domiciliation import/export, transfert international, rapatriement partiel, rétrocession simulée, contrôle des échéances, allocation simulée, audit exhaustif, moteur réglementaire paramétrable, double validation réglementaire, courriels réglementaires via SMTP de test, dashboard, rapprochement et API de simulation.

P1 : exports PDF/XLSX avancés, notifications métier par courriel hors réglementation, vues bilingues exhaustives, traitements en masse, tableaux de bord spécialisés.

Hors périmètre : connexion aux systèmes réels, ordres de paiement exécutoires, comptabilité officielle, données personnelles réelles, homologation, haute disponibilité, signature électronique qualifiée et décision réglementaire opposable.

Chaque écran affiche « POC – données fictives ». Les documents exportés portent la même mention. Aucun logo officiel ni adresse institutionnelle réelle ne doit laisser croire à une mise en service officielle.

## 3. Acteurs, périmètres et séparation des tâches

Agent banque : crée et modifie les brouillons de son institution, soumet et consulte ses dossiers. Valideur banque : contrôle les soumissions de son institution, retourne ou transmet; ne valide jamais sa propre saisie.

Agent direction nationale : instruit les dossiers transmis des institutions de son pays, demande des compléments et recommande une décision. Valideur national : statue dans le circuit simulé, sans être l'auteur de la recommandation.

Superviseur régional : consulte les six pays et leurs agrégats, traite les escalades; ne modifie pas directement les déclarations. Décideur régional : valide les demandes d'allocation selon le circuit fictif. Auditeur : lecture des dossiers et journaux dans le périmètre attribué, sans modification.

Administrateur : gère les référentiels et affectations, sans pouvoir approuver les opérations métier. Administrateur de démonstration : réinitialise uniquement le jeu fictif après confirmation et journalisation. Compte technique : accès API limité à son institution et à ses opérations.

AC-ACC-01 : un agent du Tchad ne peut consulter un dossier du Cameroun par URL directe, API, recherche ou export. AC-ACC-02 : une tentative d'auto-validation est refusée côté serveur. AC-ACC-03 : un compte désactivé ne peut plus accéder aux ressources protégées après révocation selon la politique de session.

## 4. Cycle de vie commun des dossiers

BROUILLON : modifiable par le créateur autorisé. SOUMIS : verrouillage des champs métier; en attente du contrôle banque. RETOUR_BANQUE : correction motivée, puis nouvelle soumission. TRANSMIS : contrôle banque achevé. EN_EXAMEN : dossier pris en charge par un instructeur national. COMPLEMENT_REQUIS : correction autorisée avec nouvelle version. RECOMMANDE : instruction terminée. APPROUVE ou REJETE : décision du valideur compétent. ANNULE : clôture motivée selon droits et état. Les états de règlement sont distincts des états de décision.

Chaque transition enregistre acteur, rôle, institution, date UTC, ancien et nouvel état, motif et version. Une décision finale ne peut être écrasée; une rectification crée une version liée ou un dossier correctif. Un rejet ou retour exige un motif. Les transitions non autorisées sont refusées, même par appel API direct.

AC-WF-01 : un dossier soumis ne peut être édité sans retour. AC-WF-02 : deux validations concurrentes ne produisent qu'une décision; la seconde reçoit un conflit. AC-WF-03 : le dossier retourné conserve la version initiale et son historique.

## F01. Référentiels et institutions

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Administrateur; superviseur en lecture.

Données fonctionnelles : Pays ISO, code institution unique, type, nom fictif, statut, devise ISO, précision monétaire, taux de conversion daté, source et statut de validation.

Parcours nominal : Créer les six pays et XAF, EUR, USD; enregistrer institutions fictives; activer ou désactiver; consulter et filtrer.

Règles et exceptions : Une institution appartient à un pays. Un code référencé ne peut être supprimé; désactivation sans perte historique. Taux strictement positif, date et devise de base obligatoires.

Critères d’acceptation F01-AC : Créer deux banques de même code doit échouer; une banque inactive ne peut soumettre; les anciens dossiers restent lisibles.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F02. Domiciliation import/export

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Agent banque, valideur banque, instructeur et valideur national.

Données fonctionnelles : Référence interne, sens import/export, client fictif, contrat, facture, pays contrepartie, devise, montant, date contrat, échéance, justificatifs.

Parcours nominal : Créer brouillon, joindre facture fictive, soumettre, contrôler, transmettre, instruire, décider; consulter solde et opérations liées.

Règles et exceptions : Montant positif; référence unique par institution; échéance cohérente; justificatif requis selon règle de simulation; dossier approuvé nécessaire pour rattachement dans le parcours nominal.

Critères d’acceptation F02-AC : Soumettre une exportation EUR 1 000 000; vérifier historique et référence; refuser montant nul et pièce manquante; filtrer par sens.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F03. Transferts internationaux

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Agent et valideur banque; direction nationale.

Données fonctionnelles : Référence, donneur ordre fictif, bénéficiaire fictif, pays destination, motif, devise, montant, domiciliation liée si applicable, pièces.

Parcours nominal : Saisir demande, contrôler pièces et disponibilité du dossier lié, soumettre, instruire et décider; afficher confirmation externe simulée séparément.

Règles et exceptions : Aucun paiement réel. La somme des transferts approuvés liés ne dépasse pas le plafond simulé du dossier; les exceptions exigent une règle explicite.

Critères d’acceptation F03-AC : Approuver une demande de 20 000 EUR; refuser un dépassement; rejeter avec motif; vérifier que décision et règlement sont distincts.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F04. Rapatriement des recettes export

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Agent banque; valideurs; superviseur.

Données fonctionnelles : Domiciliation export, référence encaissement, date valeur, date déclaration, devise, montant reçu, justificatif, référence externe.

Parcours nominal : Déclarer un ou plusieurs encaissements, contrôler et valider; rapprocher de la domiciliation; afficher cumul et reste à rapatrier.

Règles et exceptions : Les encaissements approuvés seuls alimentent le cumul; même devise dans P0; excédent mis en anomalie; référence externe unique dans le périmètre banque.

Critères d’acceptation F04-AC : Sur 1 000 000 EUR, approuver 600 000 puis 400 000; solde passe de 400 000 à zéro; doublon refusé; retard détecté si solde positif après échéance.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F05. Rétrocession des devises

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Agent banque; valideurs; superviseur.

Données fonctionnelles : Encaissements éligibles, base, devise, version de règle, taux fictif, montant calculé, date, référence règlement simulé.

Parcours nominal : Sélectionner encaissements approuvés, calculer, afficher détail, soumettre, approuver, recevoir confirmation simulée et rapprocher.

Règles et exceptions : Montant = base éligible × taux; arrondi selon devise; version figée; pas de double consommation de base; confirmation externe ne modifie pas la décision.

Critères d’acceptation F05-AC : Avec taux fictif 70 %, base 600 000 EUR donne 420 000 EUR; modification ultérieure du taux ne change pas le calcul approuvé; rejouer confirmation sans doublon.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F06. Allocation de devises

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Agent et valideur banque; instructeur national; décideur régional.

Données fonctionnelles : Motif, devise, montant demandé, montant accordé, échéance, pièces, décision et motif.

Parcours nominal : Soumettre, contrôler, transmettre, recommander, décider totalement ou partiellement, rejeter; simuler confirmation.

Règles et exceptions : Montant accordé entre zéro et montant demandé; rejet motivé; approbation partielle motivée; aucun débit de réserves réelles.

Critères d’acceptation F06-AC : Demande 100 000 USD, accord 60 000 USD; afficher reliquat 40 000; refuser accord supérieur; journaliser décideur distinct.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F07. Conformité et alertes

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Instructeur national; superviseur régional; auditeur.

Données fonctionnelles : Type, gravité, dossier, règle versionnée, date détection, responsable, statut, commentaire de résolution.

Parcours nominal : Détecter retard, pièce absente, écart de montant, doublon suspect; assigner, examiner, résoudre ou rouvrir.

Règles et exceptions : Une alerte active par dossier/type/règle; résolution motivée; aucune sanction automatique; règles fictives activées explicitement.

Critères d’acceptation F07-AC : Exécuter deux fois le contrôle de retard sans doublon; clôturer avec justification; rouvrir si anomalie persiste selon règle.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F08. Tableaux de bord et reporting

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Banque, direction nationale, superviseur, auditeur.

Données fonctionnelles : Période, pays, institution, devise, statut, type opération, taux de restitution daté.

Parcours nominal : Afficher volumes, montants, soldes, alertes et taux de rétrocession; filtrer, détailler et exporter CSV en P0; PDF/XLSX en P1.

Règles et exceptions : Agrégats limités aux droits; ne pas additionner des devises sans conversion; indiquer date du taux; distinguer déclaré, approuvé et confirmé.

Critères d’acceptation F08-AC : Les totaux correspondent aux lignes filtrées; un dénominateur nul affiche non applicable; export ne contient aucune ligne hors périmètre.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F09. Audit et traçabilité

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Auditeur, superviseur autorisé.

Données fonctionnelles : Identifiant événement, acteur, action, ressource, date UTC, résultat, corrélation, changements métier utiles.

Parcours nominal : Consulter et filtrer les événements; retrouver les transitions et les décisions; exporter un extrait autorisé.

Règles et exceptions : Journal append-only, protégé par droits distincts en base et application; aucun secret ni jeton; accès au journal lui-même journalisé. Les exigences détaillées F09 bis sont P0.

Critères d’acceptation F09-AC : Une approbation génère un événement; aucune route de modification du journal; tentative interdite enregistrée sans exposer données sensibles.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F10. Intégration et rapprochement

Priorité : P0 (sauf enrichissements explicitement P1).

Acteurs : Compte technique, agent rapprochement, superviseur.

Données fonctionnelles : Identifiant externe, clé idempotence, référence dossier, montant, devise, statut, date, identifiant corrélation.

Parcours nominal : Simuler CBS, douanes et règlement; recevoir confirmation ou rejet; rapprocher automatiquement sur référence/montant/devise; traiter écarts manuellement.

Règles et exceptions : Authentification et autorisation par institution; rejeu identique sans effet supplémentaire; même clé avec contenu différent refusée; écart ne confirme pas le règlement.

Critères d’acceptation F10-AC : Envoyer deux fois une confirmation identique; un seul événement de règlement; simuler écart de 1 EUR et vérifier statut A_RAPPROCHER.

Interface : liste paginée, filtres pertinents, fiche détaillée, actions autorisées selon état et rôle, historique et messages de validation explicites. Les contrôles sont appliqués côté serveur; les restrictions visuelles ne constituent pas une autorisation. Les erreurs ne doivent pas révéler de données d’une autre institution.

## F09 bis. Audit transversal obligatoire (P0)

SIGEC-AUD-001 — Toute création, modification, suppression logique ou physique autorisée, import, changement de statut, configuration, habilitation, traitement automatique, appel API mutateur, opération de maintenance ou réinitialisation doit produire une trace. Les tentatives refusées, connexions et consultations sensibles sont également tracées. Les écritures directes en base sont interdites hors maintenance contrôlée et auditée.

SIGEC-AUD-002 — Pour chaque changement, conserver le type et identifiant de l’objet, les champs modifiés, valeurs avant/après (ou référence de version), résultat, canal, identifiant de corrélation et version. Pour une création, la valeur avant est absente; pour une suppression, la valeur après est absente. Masquer secrets, mots de passe, jetons et données sensibles selon la politique de confidentialité.

SIGEC-AUD-003 — Enregistrer identifiant stable de l’auteur humain ou technique, rôle, institution, horodatage UTC, motif obligatoire pour changements sensibles et référence de ticket pour maintenance. Les traitements automatiques identifient le service et l’événement déclencheur.

SIGEC-AUD-004 — Aucun rôle applicatif, même administrateur, ne peut éditer ou supprimer un événement d’audit. Les droits de lecture et export sont séparés. Prévoir contrôle d’intégrité, sauvegarde indépendante et journalisation des accès privilégiés; la purge éventuelle relève d’une politique de conservation approuvée, tracée et distincte. Une réinitialisation du POC ne supprime pas les traces d’audit.

SIGEC-AUD-005 — Une mutation métier réussie et sa trace doivent être persistées atomiquement; si la trace obligatoire échoue, annuler la mutation. Les refus et erreurs sont journalisés séparément sans transformer un échec en succès. Les changements d’infrastructure et IAM sont collectés dans des journaux techniques corrélables.

Interface auditeur : recherche par période, acteur, institution, objet, opération et résultat; détail avant/après; export autorisé et tracé. Les filtres respectent le périmètre de l’auditeur.

## F11. Moteur réglementaire et gouvernance des changements (P0)

SIGEC-REG-001/002 — Toutes les dispositions réglementaires prises en charge (BEAC, COBAC, CEMAC/UMAC) sont administrables sans modification du code ni redéploiement : seuils, taux, plafonds, délais, assiettes, formules, conditions, exemptions, pièces, calendriers, circuits et contrôles. Aucun défaut réglementaire implicite codé en dur. Les valeurs de simulation sont des données initiales versionnées. Un processus entièrement nouveau peut nécessiter une extension du moteur; cette limite doit être signalée et non contournée par une règle arbitraire.

Données : identifiant stable, version, intitulé, autorité, référence et article du texte, lien ou pièce justificative, domaine, type et unité du paramètre, devise, conditions typées, formule contrôlée, priorité, périmètre pays/institution/opération, exemptions, dates de validité, motif, auteur, approbateur, résultat de simulation et statut. Les formules n’autorisent pas l’exécution de code arbitraire.

SIGEC-REG-003/004/008/009/012 — Historiser chaque version et sa période d’effet. Distinguer date d’approbation, date de publication et date d’effet. Conserver dans chaque décision les versions exactes des règles et les entrées nécessaires à la reproduction du calcul. Les dispositions transitoires et rétroactives nécessitent une règle explicite et approuvée; aucune réécriture silencieuse des dossiers historiques.

SIGEC-REG-005/016 — Acteurs : maker réglementaire habilité, checker réglementaire habilité distinct, auditeur en lecture. Le maker crée une version et la soumet avec motif et simulation. Le checker examine le différentiel, la référence juridique, les résultats et approuve ou rejette avec motif. Le serveur interdit l’auto-approbation par identifiant stable, même en cas de cumul de rôles, et contrôle les droits à chaque transition. Aucun administrateur technique ni compte de service ne peut contourner ce circuit.

Cycle : BROUILLON → SOUMIS → APPROUVE → PROGRAMME (si effet futur) → ACTIVE → EXPIREE/RETIREE. REJETE retourne au maker pour une nouvelle révision. Toute modification du contenu soumis invalide la validation précédente et impose une nouvelle soumission. Une version active est immuable; modification, retrait, suspension, réactivation et retour arrière passent par une nouvelle demande maker-checker. L’activation automatique ne peut appliquer qu’une version approuvée, inchangée et arrivée à échéance. Une concurrence de validation ne produit qu’une décision.

SIGEC-REG-007/013/014/015 — Avant soumission, contrôler types, unités, dates, périmètres, conflits et chevauchements; simuler sur données fictives et comparer ancienne/nouvelle version. Bloquer une règle ambiguë ou une opération sans règle applicable. Les priorités et exceptions doivent être explicites. Le checker voit les impacts et les éventuelles anomalies. Les résultats de simulation ne modifient aucune opération réelle.

SIGEC-REG-010/011 — La publication approuvée met à jour les règles applicables sans redéploiement. Les caches éventuels sont invalidés de manière cohérente; aucune instance ne doit continuer à appliquer une version obsolète après son activation. Les exceptions suivent le même cycle de validation.

SIGEC-NOT-001 — Envoyer des emails lors de la soumission (au checker), du rejet ou retour (au maker), de l’approbation, de la programmation, de l’activation, du retrait et de l’échec d’activation (aux acteurs et groupes habilités concernés). Les changements de configuration des destinataires et modèles réglementaires sont audités et soumis au même contrôle si leur modification peut neutraliser une notification obligatoire. Le contenu minimal indique identifiant, version, événement, auteur, date, référence juridique et lien sécurisé; aucune donnée confidentielle ni secret. Les destinataires sont configurables par rôle et périmètre; les événements obligatoires ne peuvent être désactivés.

SIGEC-NOT-002 — Persister la notification dans la même transaction que l’événement métier, puis envoyer de manière asynchrone. Conserver destinataire, modèle/version, identifiant de corrélation, horodatage, nombre de tentatives et statut EN_ATTENTE/ENVOYE/ECHEC. ENVOYE signifie accepté par SMTP, pas nécessairement lu ou livré. Prévoir retries bornés, alerte d’échec et reprise autorisée auditée; éviter les doublons par clé d’événement/destinataire. Un échec SMTP ne révoque pas une décision déjà validée mais doit rester visible. Le POC utilise un SMTP de test et des adresses contrôlées, sans envoi à des institutions réelles.

Interface : catalogue filtrable, formulaire typé, historique, comparaison avant/après, simulation, file de validation, calendrier d’effet, journal d’exécution et suivi des emails. Les actions sont conditionnées par rôle et état côté serveur.

## 15. Documents, notifications et ergonomie

Les pièces fictives PDF, PNG et JPEG sont limitées à 10 Mo par fichier (hypothèse POC). Vérifier taille, type réel, nom neutralisé et autorisation de téléchargement. Stockage privé; aucun lien public permanent. Une pièce remplacée reste référencée dans la version précédente. Un fichier invalide est refusé; un fichier non analysé ne doit pas être rendu disponible si un contrôle antivirus est exigé.

Notifications internes P0 : soumission, retour, décision, alerte assignée et confirmation de règlement. Lien vers dossier autorisé; statut lu/non lu; pas de données sensibles dans le titre. Courriel métier hors réglementation P1. Courriels réglementaires P0 obligatoires selon F11.

Navigation : tableau de bord, opérations, conformité, rapports, administration selon profil. Français par défaut; libellés externalisés pour anglais. Dates affichées avec fuseau explicite; montants avec devise; erreurs accessibles au clavier et associées au champ.

AC-UX-01 : un utilisateur retrouve un dossier par référence et voit uniquement les actions autorisées. AC-DOC-01 : fichier trop volumineux ou non autorisé refusé; accès inter-institution interdit.

## 16. Règles transversales et paramètres à valider

R01 : montants positifs, décimaux exacts, devise obligatoire. R02 : séparation maker-checker. R03 : transitions contrôlées. R04 : échéance dépassée si date de référence strictement supérieure et solde positif. R05 : calcul rétrocession selon base et taux versionnés. R06 : conservation du résultat et de la version. R07 : idempotence externe. R08 : correction historisée. R09 : aucun mouvement réel. R10 : conversion datée pour agrégats.

Paramètres fictifs initiaux : taux de rétrocession 70 %, délai export 90 jours calendaires, seuil d'écart de rapprochement zéro dans la devise de transaction. Ces valeurs sont uniquement des fixtures de test, sans prétention réglementaire. Les règles réelles, exemptions, délais, assiettes, calendriers, pièces et circuits doivent être confirmés par la BEAC.

Chaque règle comporte code, version, date effet, date fin éventuelle, source, statut selon F11, auteur et approbateur. Une règle active ne se modifie pas en place. En l'absence de règle applicable, le calcul est bloqué avec message explicite.

Pour P0, la date d'éligibilité au calcul est la date de valeur de l'encaissement; cette convention est à valider. Les montants EUR et USD sont arrondis à deux décimales, XAF à zéro, mode HALF_UP pour la simulation.

## 17. Exigences non fonctionnelles et exploitation

Cibles POC à mesurer : 20 utilisateurs simultanés, 10 000 dossiers synthétiques, 95 % des consultations courantes sous 2 secondes hors réseau externe; exports lourds hors cible. Aucun engagement de capacité production.

Sécurité : HTTPS, MFA pour comptes interactifs de démonstration, autorisation serveur, limitation de débit, sessions expirables, secrets hors Git, base non exposée, sauvegarde et restauration testées. Les détails techniques relèvent du document 10.

Disponibilité : serveur unique sans garantie HA. Cibles de démonstration RPO 24 h et RTO 4 h, à vérifier par exercice de restauration. Réinitialisation réservée à l'administrateur de démo avec confirmation; sauvegarder l'état avant reset si nécessaire.

Portabilité : configuration par environnement, adaptateurs externes remplaçables, migrations versionnées, données de test séparées, aucun couplage obligatoire à DigitalOcean dans le métier.

## 18. Scénarios de recette et données fictives

T01 : créer institution et utilisateurs; vérifier cloisonnement pays/banque (F01, ACC).

T02 : domicilier export 1 000 000 EUR; soumettre et approuver par acteurs distincts (F02).

T03 : approuver deux rapatriements 600 000 et 400 000 EUR; contrôler soldes (F04).

T04 : appliquer taux fictif 70 % sur chaque encaissement; total 700 000 EUR; vérifier absence de double base (F05).

T05 : domicilier import 50 000 EUR; approuver transfert 20 000 EUR; refuser dépassement de 30 000 EUR restant (F03).

T06 : créer export en retard avec solde positif; détecter une seule alerte (F07).

T07 : demander 100 000 USD, accorder 60 000 USD, vérifier reliquat (F06).

T08 : rejouer confirmation externe et simuler écart de montant (F10).

T09 : comparer dashboard et export aux dossiers autorisés, vérifier taux et devise (F08).

T10 : vérifier audit, refus auto-validation, accès direct interdit, conflit de décision (F09, ACC, WF).

T11 : modifier une règle active par nouvelle version; vérifier invariance des calculs historiques (F05).

T12 : restaurer la sauvegarde dans un environnement isolé et relancer les scénarios critiques.

T13 — Audit exhaustif : créer, modifier, désactiver, importer, changer un rôle et exécuter un traitement automatique; vérifier acteur, avant/après, date et corrélation. Simuler un échec de persistance de l’audit : aucune mutation métier ne doit subsister. Vérifier refus de modification du journal et conservation après réinitialisation.

T14 — Maker-checker : soumettre un taux fictif de 70 à 80 %, tenter l’auto-approbation par API avec cumul de rôles (refus), puis approuver par un second utilisateur. Vérifier date future, activation à échéance et invariance du calcul historique. Modifier le contenu soumis : nouvelle validation obligatoire. Tester retrait et conflit de versions.

T15 — Notifications : vérifier les emails de soumission, rejet, approbation et activation dans la boîte SMTP de test; simuler panne SMTP, contrôler statut, alerte et reprise sans double événement métier. Vérifier absence de données sensibles et destinataires autorisés.

T16 — Paramétrage : changer seuil, délai, formule et exemption via interface sans redéploiement; vérifier effet sur nouvelles opérations et blocage en absence de règle applicable. Tester chevauchement ambigu, formule interdite et accès inter-institution.

Chaque test conserve préconditions, données, étapes, résultat attendu, résultat obtenu, preuve, statut et anomalie liée. Les six pays sont représentés par au moins deux institutions fictives chacun; aucun nom réel de client.

## 19. Plan de livraison et critères de sortie

J1–J4 : socle, référentiels, authentification, audit transversal et première version en ligne. J5–J8 : habilitations, workflow commun, moteur réglementaire et domiciliation. J9–J13 : transferts, rapatriements, rétrocessions. J14–J17 : allocation, alertes, reporting et audit. J18–J20 : simulateurs, tests, corrections, démonstration. Replanifier si nécessaire pour couvrir les nouvelles exigences P0, sans les dégrader. Les dépendances critiques sont le workflow, les référentiels et les autorisations; le reporting dépend des états métier stabilisés.

Sortie POC : tous les parcours P0 nominaux et négatifs critiques réussis; aucune anomalie bloquante ou critique ouverte; isolation et séparation des tâches vérifiées; sauvegarde restaurée; documentation d'installation et guide de démonstration disponibles; règles fictives identifiées; tests T13 à T16 réussis, y compris audit, double validation et notifications; validation écrite du propriétaire produit.

Si le délai est insuffisant, réduire les enrichissements P1 et la profondeur des écrans, jamais les contrôles de sécurité ou l'intégrité financière. Les fonctionnalités incomplètes sont masquées ou explicitement identifiées comme non disponibles.

## 20. Questions ouvertes et validation

Q01 — BEAC : quels circuits de décision réels et délégations par type d'opération ? Q02 — BEAC : quelles règles, exemptions et échéances applicables ? Q03 — BEAC : quels systèmes, formats et identifiants d'interconnexion ? Q04 — BEAC : quelles contraintes de résidence, conservation et sécurité ? Q05 — propriétaire : identité graphique et langues de démonstration ? Q06 — propriétaire : arbitrage P1 et disponibilité pour recette quotidienne ? Q07 — équipe technique : versions compatibles et dimensionnement mesuré ?

Validation documentaire : propriétaire produit — à signer; responsable technique — à signer; référent métier — à désigner. Statut : projet pour validation, aucune approbation institutionnelle présumée.

Documents dépendants à actualiser : 02 technique, 03 architecture, 04 arborescence, 05 MCD, 06 MPD, 07 règles, 08 API, 09 UI, 10 sécurité, 11 déploiement, 12 tests, 13 données, 14 backlog, 15 Codex et 16 démonstration.
