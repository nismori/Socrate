# Le dîner des philosophes en microservices
 
Projet pédagogique – Master Informatique.
Du comportement naïf à l'exclusion mutuelle distribuée et à l'interblocage.
 
> **Auteurs :** Victor Asma Nathan
 
---
 
## Sommaire
 
1. [Présentation](#présentation)
2. [Architecture](#architecture)
3. [Les étapes du projet](#les-étapes-du-projet)
4. [Le protocole distribué par jetons (partie 3.3)](#le-protocole-distribué-par-jetons-partie-33)
5. [Difficultés rencontrées et solutions](#difficultés-rencontrées-et-solutions)
6. [Installation et exécution](#installation-et-exécution)
7. [Tests](#tests)
8. [Limites](#limites)
 
---
 
## Présentation
 
N philosophes exécutent chacun une boucle infinie :
 
```
Penser ──> Avoir faim ──> Manger ──> Penser
```
 
Chaque philosophe est un **microservice Spring Boot**. Les services communiquent par **messages HTTP**.
Le projet explore progressivement le problème de l'exclusion mutuelle, en commençant par une version sans contrainte, puis avec un superviseur central, puis avec un protocole entièrement distribué.
 
## Architecture
 
| Service | Rôle |
|---|---|
| `philosopher-service` | Un philosophe (N instances indépendantes). Pense, a faim, mange. |
| `monitor-service` | Reçoit les événements `HUNGRY`, `EATING`, `DONE` et fournit un tableau de bord. |
| `supervisor-service` | Utilisé aux parties 2 et 3.1/3.2 uniquement : gère l'état des fourchettes. |
 
Chaque événement émis par un philosophe porte une **horloge logique locale**, ce qui permet au moniteur de reconstruire l'historique.
 
> À compléter : schéma d'architecture, ports utilisés, structure du dépôt.
 
## Les étapes du projet
 
### Partie 1 : philosophes gâtés
- N instances indépendantes, durées de réflexion et de repas aléatoires.
- Aucune ressource partagée : tous les philosophes peuvent manger en même temps.
- Un moniteur observe les événements via un tableau de bord.
 
### Partie 2 : superviseur naïf
- Un philosophe qui a faim demande une fourchette au superviseur, puis la seconde.
- Le superviseur n'attribue et ne libère que des fourchettes, sans contrôle global de cohérence.
- **Failles observées :**
  - le superviseur ne sait pas s'il y a assez de fourchettes pour que des philosophes puissent manger ;
  - si deux philosophes demandent des fourchettes, ils peuvent se bloquer mutuellement avec une seule fourchette chacun.
 
### Partie 3.1 / 3.2 : section critique avec verrou
- Les requêtes sont traitées par plusieurs threads, donc l'accès à l'état des fourchettes doit être atomique.
- Vérification et réservation des deux fourchettes dans une section critique verrouillée.
- Limite : le superviseur reste un point central de décision.
 
### Partie 3.3 : protocole distribué par jetons
Voir la section suivante.

### Partie 4 : Tests unitaires et tests d’intégration
Voir le chapitre consacré.
 
## Le protocole distribué par jetons (partie 3.3)
 
**Principe :** chaque fourchette est associée à un jeton unique, qui représente le droit exclusif de l'utiliser. Chaque philosophe `Pi` gère la fourchette `Fi`. Il n'existe ni superviseur ni service dédié aux fourchettes : les jetons circulent entre les philosophes.
 
### Ordre de priorité
- Horloge logique de **Lamport** : la demande ayant la plus petite horloge passe en premier (la plus ancienne).
- En cas d'égalité, le **plus petit identifiant** passe en premier.
- Il n'y a donc jamais d'égalité : tous les philosophes s'accordent sur l'ordre sans se concerter.
- Pourquoi Lamport : il n'existe pas d'horloge commune entre les services.
 
### Déroulement
1. Un philosophe qui a faim **tire 2 fourchettes différentes au hasard**.
2. Il **diffuse sa demande** (identifiant + horloge de Lamport) à tous les autres.
3. Chaque philosophe mémorise les demandes reçues.
4. Un philosophe qui détient un jeton examine toutes les demandes qui visent cette fourchette (la sienne comprise) et **donne le jeton à la plus prioritaire**, même s'il attend encore sa seconde fourchette.
5. Il ne **garde** le jeton que s'il est en train de manger, et le récupère plus tard quand c'est son tour.
6. Il mange lorsqu'il détient les deux jetons.
7. Après avoir mangé, il **redemande avec une horloge plus grande** : il passe derrière ceux qui attendent déjà.
 
### Propriétés visées
- **Exclusion mutuelle :** un jeton unique par fourchette.
- **Pas d'interblocage :** ordre total des demandes, donc pas de cycle d'attente ; un jeton cédé même en attente évite de bloquer une ressource en attendant l'autre.
- **Pas de famine :** l'horloge augmente à chaque nouvelle demande, donc un philosophe repasse derrière ceux qui attendent.
 
> Ces propriétés sont justifiées par un raisonnement de conception, pas par une preuve formelle (voir [Limites](#limites)).
 
## Difficultés rencontrées et solutions
 
Tous ces problèmes ont été diagnostiqués grâce aux logs (demande, envoie, reçoit, mange) en cherchant quel jeton tournait en rond ou n'arrivait jamais.
 
| Symptôme | Cause | Solution |
|---|---|---|
| Tout se fige à partir de 4 philosophes ; un même jeton fait des allers-retours entre 2 philosophes | Envois HTTP synchrones qui s'imbriquent | File d'envoi sur un seul thread : on décide qui reçoit quoi, puis on envoie en arrière-plan, dans l'ordre |
| Blocage dès 3 philosophes | La liste en configuration contenait 4 adresses : un philosophe tirait la fourchette 3, qui n'existait pas | Liste dynamique ne comptant que les philosophes réellement lancés, rafraîchie toutes les 2 s |
| Après relance d'un philosophe : vieilles demandes et jetons en double | Aucune notion de « vie » d'un service | Session pour oublier le passé, version sur les jetons pour ignorer les doublons, et interrogation des autres au démarrage avant de recréer le jeton |
 
## Installation et exécution
 
**Prérequis :** Java 27, Maven.
 
```bash
# Récupérer le dépôt
git clone https://github.com/nismori/Socrate
cd https://github.com/nismori/Socrate

# Lancer le moniteur
./mvnw -pl monitor-service spring-boot:run
 
# Lancer N philosophes
./mvnw -pl philosopher-service spring-boot:run -Dspring-boot.run.arguments=--server.port=8082
./mvnw -pl philosopher-service spring-boot:run -Dspring-boot.run.arguments=--server.port=8083
./mvnw -pl philosopher-service spring-boot:run -Dspring-boot.run.arguments=--server.port=8084
etc...
```
 
Tableau de bord du moniteur : `localhost:8080`
 
## Tests unitaires et tests d’intégration
 
| Type | Contenu | Statut |
|---|---|---|
| Unitaires (JUnit 5, Mockito) | traitement des demandes horodatées, gestion des jetons, erreurs | Fonctionnel |
| Intégration | plusieurs philosophes, diffusion, transfert des jetons | Non fait |
| Concurrence | une même fourchette jamais attribuée à deux philosophes | Non fait |
| Résilience | délais, indisponibilités, relance d'un philosophe | Non fait |
 
Exécution : `test -Dtest=SupervisorControllerTests -pl supervisor-service` : Pour les tests unitaires, avec un exécutable maven.
 
## Limites
 
- Les propriétés d'absence d'interblocage et de famine reposent sur un **argument de conception**, pas sur une vérification formelle.
- Les tests montrent des exécutions particulières, pas toutes les exécutions possibles.
- La gestion du groupe dynamique (philosophes qui arrivent ou repartent) et des relances est **pragmatique** : rafraîchissement périodique, session, version des jetons.
 
## Ce qui reste à faire
 
- Partie 3.4 : comparaison avec un outil de coordination distribuée (ZooKeeper ou équivalent)
- Partie 4 : stratégie de tests complète et analyse des résultats
- Partie 5 : architecture Master–Worker (calcul distribué sur un graphe)
- Partie 6 : approche DevOps (Docker, Kafka, Kubernetes, CI/CD)
 
