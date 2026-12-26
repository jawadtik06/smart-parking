# Scenarios de tests et de demonstration

Trois niveaux: la suite unitaire JUnit 5 (`mvn clean test`, 110 tests), la campagne
automatisee `scripts/run-scenarios.sh` (12 scenarios RMI de bout en bout) et la
demonstration manuelle depuis l'interface Swing.

## 0. Suite unitaire JUnit 5 (`mvn clean test`)

La suite couvre chaque module sans reseau: parseur JSON et protocole (`common`),
coeur metier du serveur (etats UDP, reservations concurrentes, droits de proprietaire,
alertes sans doublon, historique borne, utilisateurs et jetons), threads reeels UDP/TCP
des deux cotes (dont la reconnexion TCP de l'agent apres fermeture cote serveur et la
conservation des evenements pendant une coupure simulee), etat local de l'agent, modele
et controleur MVC du client (service RMI factice, expiration de session) ainsi que le
localisateur RMI du module scenario. Le detail par module figure dans
`docs/GUIDE_INSTALLATION_UTILISATION.md` (section 2.1).

## 1. Campagne automatisee (client de test RMI)

Le script demarre un serveur dedie (UDP 6100 / TCP 6101 / RMI 1109, timeout d'inactivite
8 s, seuil d'alerte 70%) puis trois agents, dont PARKING_03 (12 places) configure pour
remplir rapidement et couper periodiquement sa communication (18 s toutes les 45 s).

Verifications executees par `com.parking.scenario.ScenarioTest`:

| # | Verifications | Mecanisme demontre |
|---|---|---|
| 1 | Login administrateur, login utilisateur, refus d'un mauvais mot de passe | Authentification et roles (RMI) |
| 2 | Trois parkings enregistres, etats consolides avec places occupees > 0 | REGISTER TCP + trames UDP periodiques |
| 3 | Recherche par identifiant, filtrage par ville, filtrage par disponibilite | Services de recherche RMI |
| 4 | 8 reservations simultanees reussies, toutes sur des places distinctes | Concurrence: sections critiques par parking |
| 5 | Double reservation d'une meme place refusee (`ParkingServiceException`) | Coherence des donnees |
| 6 | Cycle reserve -> arrivee -> liberation, statut final COMPLETED | Commandes TCP OCCUPY_PLACE / FREE_PLACE |
| 7 | Annulation d'une reservation active (statut CANCELLED) | Commande TCP CANCEL_PLACE |
| 8 | L'utilisateur USER ne voit que ses reservations | Isolation par role |
| 9 | Alerte de seuil (>= 70%) ou parking complet diffusee | Moteur d'alertes configure |
| 10 | PARKING_03 passe OFFLINE apres coupure simulee, puis revient ONLINE | Detection d'inactivite + recuperation |
| 11 | Historique alimente: registres, evenements TCP, AGENT_OFFLINE | Journalisation serveur |
| 12 | Exports CSV statistiques et historique, export refuse au role USER | Statistiques et droit ADMIN |

Resultat observe lors de la derniere execution: `23 reussi(s), 0 echec(s)`. Les traces
completes sont conservees dans `logs/server-scenario.out`, `logs/agent-agent-scenario-0X.out`
et `logs/history-scenario.log`. Extrait representatif de l'historique:

```
REGISTER  | PARKING_01 | SYSTEM | Agent enregistre (Parking Centre-Ville, Casablanca, 40 places)
ALERT     | PARKING_03 | SYSTEM | Seuil d'occupation depasse
EVENT_FULL| PARKING_03 | AGENT  | Occupation complete du parking
RESERVATION | PARKING_01 | admin | Reservation de la place P003 (R1)
ARRIVAL  | PARKING_01 | admin | Arrivee confirmee: place P004 occupee
DEPARTURE| PARKING_01 | admin | Place P004 liberee, reservation terminee
AGENT_OFFLINE | PARKING_03 | SYSTEM | Agent inactif: aucun message depuis plus de 8 s
AGENT_ONLINE  | PARKING_03 | SYSTEM | Communication retablie avec l'agent
```

## 2. Demonstration manuelle recommandee (10 a 15 minutes)

1. Compiler puis lancer le serveur (`scripts/start-server.sh`), les trois agents
   (`start-agent.sh config/agent-0X.properties`) et l'interface (`start-client.sh`).
2. Onglet Tableau de bord: montrer les colonnes total/occupees/reservees/disponibles, le
   taux colore, le statut ONLINE des agents et la mise a jour automatique toutes les 2 s.
3. Recherche: filtrer sur `PARKING_01`, sur la ville `Aeroport`, cocher
   "Disponible uniquement" puis reinitialiser.
4. Reservations: creer une reservation automatique sur PARKING_02, puis une reservation
   de la place `P005`; tenter deux fois la meme place pour montrer le refus; confirmer
   l'arrivee puis liberer la place; annuler une autre reservation.
5. Alerte de seuil: PARKING_03 se remplit en quelques dizaines de secondes; le bandeau
   d'alertes du tableau de bord et l'onglet Alertes affichent le depassement du seuil
   puis le parking complet.
6. Agent inactif: la coupure simulee de PARKING_03 (30 s) fait passer son statut OFFLINE
   dans le tableau de bord et declenche l'alerte AGENT_OFFLINE; au retablissement le
   statut redevient ONLINE et l'alerte est resolue.
7. Historique et exports: consulter l'onglet Historique (registres, evenements TCP,
   operations de reservation), puis exporter l'historique et les statistiques en CSV avec
   le compte admin; montrer que le compte user1 ne peut pas exporter.
8. Arret d'un agent (Ctrl+C sur PARKING_02): message BYE, passage immediat OFFLINE,
   trace dans l'historique.

## 3. Tests de robustesse complementaires

- Tuer brutalement un agent (kill -9): passage OFFLINE apres le timeout (20 s en
  demonstration) au lieu de l'arret immediat.
- Relancer l'agent interrompu: SYNC TCP des places reservees, retour ONLINE sans perte
  de coherence des reservations en cours.
- Lancer plusieurs agents supplementaires (copie d'un fichier de configuration avec un
  nouvel `agent.parkingId`) pour montrer le traitement simultane de plusieurs connexions
  TCP cote serveur.
