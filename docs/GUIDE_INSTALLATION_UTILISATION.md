# Guide d'installation et d'utilisation

## 1. Prerequis

- Java (JDK) 21 ou superieur (`java -version`, `javac -version`).
- Bash pour les scripts fournis (Linux/macOS; sous Windows, utiliser Git Bash ou adapter).
- Aucune bibliotheque externe: le projet n'utilise que le JDK (y compris Swing et RMI).
  La police Overpass (licence SIL OFL) est embarquee dans le module client.
- Un environnement graphique est necessaire pour l'interface Desktop Swing (option 1 retenue).

## 2. Compilation et tests

Build principal et unique: **Apache Maven** (JDK 21 requis).

```bash
cd smart-parking
mvn clean test      # compilation + suite unitaire JUnit 5 (124 tests)
mvn clean package   # tests + jars par module + jar client autonome app/target/parking-app.jar
```

Le build Maven produit un jar par module (`common/target/parking-common-1.0.0.jar`, etc.)
et l'archive executable autonome `app/target/parking-app.jar`. Ce jar est la
distribution client: il ombrage uniquement les modules `client` et `common` (interface
Swing + modele partage); le serveur, les agents et le client de scenarios n'y sont pas
embarques. La classe principale `com.parking.client.ClientMain` est inscrite au
manifest, y compris dans le jar ombrage; serveur, agents et client de scenarios se
lancent depuis les classpaths Maven des modules concernes (voir section 4). Ne copiez
pas d'autres jars dans `app/target/`: la cible Maven est regeneree par
`mvn clean package`. Sous WSLg, lancez le client via `scripts/start-client.sh`, qui
applique les variables d'affichage (XWayland, rendu logiciel) necessaires a Swing.

### 2.1 Suite unitaire JUnit 5 (`mvn clean test`)

| Module | Classes de test | Couverture |
|---|---|---|
| `common` | `JsonTest`, `ProtocolTest` | parseur/serialiseur JSON (echappements, tableaux, erreurs), constantes de protocole, contrat RMI (exceptions declarees), DTO serialisables |
| `server` | `ParkingRegistryTest`, `RmiParkingServiceImplTest`, `AlertBoardTest`, `HistoryLogTest`, `UserStoreTest`, `ServerNetworkTest` | enregistrement et etats UDP, cycle de vie des reservations, verrou par parking (8 reservations concurrentes, place contestee), droits de proprietaire/administrateur, refus des parkings hors ligne, alertes de seuil/complet sans doublon, historique borne a 5000 entrees + CSV, jetons et roles, threads UDP et TCP reeles (trames invalides ignorees, SYNC renvoye) |
| `agent` | `AgentStateTest`, `AgentConfigTest`, `TcpEventLinkTest`, `AgentThreadsTest` | places et commandes serveur, trame d'etat UDP, evenements FULL/AVAILABLE, chargement de configuration, lien TCP avec REGISTER puis **reconnexion automatique apres fermeture cote serveur**, evenements conserves pendant une coupure, emission UDP suspendue pendant une coupure, message BYE |
| `client` | `ClientControllerTest`, `ClientModelTest`, `UserMessageTest`, `ReservationsPanelNormalizeTest`, `LabelsTest`, `RowsTableTest`, `BayTest` | controleur MVC avec service RMI factice (login, filtres memorises, actions, expiration de session, export CSV), modele et notifications sur l'EDT, traduction des erreurs reseau, normalisation des saisies de place, vocabulaire de l'interface, tableau a selection et tri persistants, echelle du panneau |
| `scenario` | `ServiceStubTest` | echec explicite du localisateur RMI hors serveur |

## 3. Configuration

| Fichier | Role |
|---|---|
| `config/server.properties` | Ports UDP/TCP/RMI, timeout d'inactivite, seuil d'alerte, fichiers |
| `config/users.properties` | Comptes (`user = sha256(motdepasse):ROLE`) |
| `config/agent-01/02/03.properties` | Un agent par parking: identite, nombre de places, probabilites de simulation, coupures |
| `config/server-scenario.properties`, `config/agent-scenario-0X.properties` | Variante a timeout court pour la campagne automatisee |

Parametres d'agent importants:

- `agent.parkingId`, `agent.parkingName`, `agent.city`, `agent.totalPlaces`: identite du parking.
- `agent.state.interval.ms`: periode d'emission UDP des etats.
- `agent.sim.tick.ms`, `agent.sim.arrival.prob`, `agent.sim.departure.prob`: vitesse de simulation.
- `agent.sim.anomaly.prob`: probabilite d'anomalie capteur par pas de simulation.
- `agent.maintenance.every.ms`: evenement configure (maintenance) emis periodiquement.
- `agent.outage.enabled/duration/every`: coupure de communication simulee.

Pour lancer plusieurs agents sur la meme machine, dupliquez un fichier `agent-0X.properties`
en changeant `agent.parkingId` (les ports restent ceux du serveur).

## 4. Lancement de la demonstration

Cinq terminaux (ou onglets):

```bash
bash scripts/start-server.sh                      # serveur central
bash scripts/start-agent.sh config/agent-01.properties
bash scripts/start-agent.sh config/agent-02.properties
bash scripts/start-agent.sh config/agent-03.properties   # inclut des coupures simulees
bash scripts/start-client.sh                     # interface Swing
```

`bash scripts/start-all-agents.sh` ouvre les trois agents dans des terminaux graphiques si
gnome-terminal ou xterm est disponible. Sur plusieurs machines, indiquez l'hote du serveur dans
`server.host` des configurations d'agents et lancez le client avec
`bash scripts/start-client.sh <hote> <port-rmi>`.

## 5. Interface Desktop (option 1: Swing + MVC + RMI)

Authentification: `admin / admin123` (role ADMIN) ou `user1 / user123` (role USER).

Vue **Tableau de bord**: un panneau de jalonnement liste les parkings avec leur nombre de
places libres (vert, jaune a partir de 80 % de places prises), "Complet" ou "Hors ligne".
Les places de chaque parking sont dessinees a la meme echelle: occupees, reservees, libres.
C'est un comptage et non un plan, le serveur ne transmettant pas la position des places.
La recherche, la ville et "Avec places libres" filtrent la liste pendant la saisie. Le volet
de droite donne les chiffres du parking selectionne, ses alertes et les deux facons de
reserver: premiere place libre ou place precise. Double-clic ou Entree reserve aussi.

Vue **Reservations**: le champ Place vide reserve la premiere place libre; `P005` ou `5`
reserve cette place. Le volet de droite montre l'etape de la reservation selectionnee et
uniquement les actions permises: confirmer l'arrivee, liberer la place, annuler.
Statuts affiches: Reservee (`ACTIVE`), Sur place (`IN_USE`), Terminee (`COMPLETED`),
Annulee (`CANCELLED`).

Vue **Historique**: journal des enregistrements d'agents, evenements TCP, reservations,
arrivees, departs, annulations, alertes. Un clic sur un en-tete trie la colonne. Export CSV
de l'historique et des statistiques (role administrateur uniquement).

Vue **Alertes**: alertes actives (seuil d'occupation, parking complet, agent
indisponible, anomalie capteur). Leur nombre est rappele dans la barre de navigation.

L'apparence est definie dans le paquet `com.parking.client.view.ui`: couleurs, typographie
et mesures dans `Theme`, rendu des composants Swing dans `SignLookAndFeel`.

L'interface se rafraichit automatiquement toutes les 4 secondes (javax.swing.Timer +
appels RMI executes hors du thread EDT via SwingWorker); F5 actualise immediatement.

## 6. Campagne de tests automatisee

Deux niveaux de verification:

```bash
mvn clean test                 # suite unitaire JUnit 5 (124 tests, see section 2.1)
bash scripts/run-scenarios.sh  # campagne RMI de bout en bout, serveur dedie 6100/6101/1109
```

Le script demarre un serveur dedie (ports UDP 6100 / TCP 6101 / RMI 1109, timeout
d'inactivite 8 s) puis trois agents dont un avec coupures periodiques, execute le client
de scenarios RMI puis arrete les processus. Les journaux produits sont conserves dans
`logs/` (`server-scenario.out`, `agent-agent-scenario-0X.out`, `history-scenario.log`).

Resultat attendu: 23 verifications reussies, 0 echec, couvrant authentification et roles,
communications UDP/TCP consolides, recherche et filtrage, reservations simultanees sans
double attribution, refus de double reservation, cycle arrivee/liberation, annulation,
isolation des reservations par utilisateur, alertes de seuil, detection puis retour d'un
agent inactif, historique et exports CSV. Les details sont dans `docs/SCENARIOS_TESTS.md`.

## 7. Arrets et incidents

- Ctrl+C sur un agent declenche un message UDP `BYE`: le serveur marque immediatement le
  parking OFFLINE et le journalise.
- Un agent tue brutalement cesse d'emettre: le serveur le declare OFFLINE apres le timeout
  d'inactivite (20 s en mode demonstration, 8 s en mode test).
- Les fichiers `logs/history.log` (demonstration) et `logs/history-scenario.log` (tests)
  conservent la trace complete des operations.
