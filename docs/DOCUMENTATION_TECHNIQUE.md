# Documentation technique - Systeme de gestion intelligente de parkings

Projet Multi-threading et Programmation Reseaux. Java 21, sans dependance externe.
Communications: sockets **UDP** (etats periodiques), sockets **TCP** (evenements et
commandes), **Java RMI** (services consommes par l'interface Desktop Swing et par le
client de test). Interface retenue: option 1 (Swing, architecture MVC, acces RMI).

---

## 1. Vue d'ensemble de l'architecture

Le systeme comporte trois categories de composants: plusieurs agents (un par parking
distant), un serveur central unique, et des clients d'interface (Desktop Swing) ou de test.

```mermaid
flowchart LR
    subgraph Agents["Agents (1 thread-group par parking)"]
        A1["Agent PARKING_01"]
        A2["Agent PARKING_02"]
        A3["Agent PARKING_03 (coupures simulees)"]
    end
    subgraph Serveur["Serveur central"]
        UDP["Thread UDP (etats)"]
        TCP["Threads TCP (evenements + commandes)"]
        REG["Registre des parkings (places, reservations)"]
        MON["Moniteur d'inactivite"]
        RMI["Service RMI ParkingService"]
        HIST["Historique + alertes"]
    end
    UI["Interface Swing (MVC)"]
    TST["Client de test (scenarios)"]

    A1 & A2 & A3 -->|"UDP: STATE periodique"| UDP
    A1 & A2 & A3 -->|"TCP: REGISTER / EVENT"| TCP
    TCP -->|"CMD (reserve, occupe, libere)"| A1 & A2 & A3
    UDP --> REG
    TCP --> REG
    MON --> REG
    REG --> HIST
    REG --> RMI
    RMI -->|RMI/JRMP| UI
    RMI -->|RMI/JRMP| TST
```

Repartition des responsabilites:

- **Agent** (`module agent`): identite du parking, simulation des capteurs (arrivees et
  departs de vehicules), calcul des disponibilites, emission UDP periodique, emission TCP
  des evenements importants, application des commandes de reservation envoyees par le
  serveur, simulation optionnelle d'interruption de communication.
- **Serveur central** (`module server`): reception UDP des etats, serveur TCP multi-agents,
  registre des parkings et model des places, gestion concurrente des reservations,
  alertes configurables, detection des agents inactifs, historique, statistiques et
  export CSV, publication du service RMI.
- **Interface Desktop** (`module client`): MVC Swing consommant exclusivement les services
  RMI: tableau de bord, recherche/filtrage, reservations, historique, alertes, exports.
- **Module scenario** (`module scenario`): client Java de demonstration et de tests
  automatiques des services RMI (reservation concurrente, alertes, inactivite, CSV).
- **Module commun** (`module common`): DTO serialisables, interface distante `ParkingService`,
  constantes de protocole, utilitaire JSON (ecriture et lecture complet, sans bibliotheque).
- **Module d'agregation** (`module app`): distribution client autonome
  `app/target/parking-app.jar`, jar executable ombrage des seuls modules `client` et
  `common` (interface Swing + modele partage); le serveur, les agents et le client de
  scenarios ne sont pas embarques et se lancent depuis les classpaths Maven de leurs
  modules. Le build Maven produit aussi un jar par module.

## 2. Diagramme de cas d'utilisation

Acteurs: **gestionnaire** (role USER), **administrateur** (role ADMIN), **agent logiciel**
(systeme), **moniteur de supervision** (systeme).

```mermaid
flowchart TB
    U(("Gestionnaire (USER)"))
    A(("Administrateur (ADMIN)"))
    AG(("Agent logiciel"))
    M(("Moniteur serveur"))

    UC1["Consulter le tableau de bord des parkings"]
    UC2["Rechercher / filtrer les parkings (id, ville, disponibilite)"]
    UC3["Consulter le detail d'un parking"]
    UC4["Reserver une place (automatique ou place precise)"]
    UC5["Annuler une reservation"]
    UC6["Confirmer l'arrivee du vehicule"]
    UC7["Liberer la place au depart"]
    UC8["Consulter l'historique et les alertes"]
    UC9["Exporter historique et statistiques (CSV)"]
    UC10["S'authentifier (roles USER/ADMIN)"]
    UC11["Transmettre son etat periodique (UDP)"]
    UC12["Signaler un evenement important (TCP)"]
    UC13["Appliquer les commandes de reservation"]
    UC14["Detecter un agent inactif"]
    UC15["Declencher les alertes de seuil et de complet"]

    U --> UC10
    U --> UC1
    U --> UC2
    U --> UC3
    U --> UC4
    U --> UC5
    U --> UC6
    U --> UC7
    U --> UC8
    A --> UC9
    AG --> UC11
    AG --> UC12
    AG --> UC13
    M --> UC14
    M --> UC15
```

## 3. Diagramme de classes (structure simplifiee)

```mermaid
classDiagram
    direction LR

    class ParkingAgent {
        +main(String[] args)$
    }
    class AgentConfig {
        +parkingId : String
        +totalPlaces : int
        +stateIntervalMs : long
    }
    class AgentState {
        -simOccupied : Set~String~
        -serverManaged : Map~String,String~
        +simulateStep()
        +buildStateJson() String
        +applyServerCommand(action, placeId, reserved)
        +occupiedCount() int
    }
    class SimulationThread
    class UdpStateSender {
        +sendBye()
    }
    class TcpEventLink {
        -eventQueue : BlockingQueue~String~
    }
    class OutageSimulator

    class ServerMain {
        +main(String[] args)$
    }
    class ServerConfig
    class ParkingRegistry {
        -parkings : ConcurrentHashMap~String,ParkingRecord~
        -reservationsById : ConcurrentHashMap~String,Reservation~
        +registerAgent(id, name, city, total, link)
        +applyAgentMessage(Map)
        +applyAgentEvent(Map, link)
        +reserve(user, parkingId, placeId) ReservationDto
        +cancelReservation(user, admin, id)
        +confirmArrival(user, admin, id)
        +releasePlace(user, admin, id)
        +search(q, city, onlyAvailable)
        +detectInactiveAgents()
        +statisticsCsv() String
    }
    class ParkingRecord {
        -occupiedFromAgent : Set~String~
        -managed : Map~String,String~
        -reservations : Map~String,Reservation~
        -lastSeenMs : long
        -online : boolean
    }
    class Reservation {
        +id : String
        +placeId : String
        +status : volatile String
    }
    class UdpReceiverThread
    class TcpAcceptorThread
    class TcpAgentHandler
    class InactivityMonitor
    class HistoryLog {
        +add(type, parkingId, actor, details)
        +toCsv() String
    }
    class AlertBoard {
        +raise(type, parkingId, message)
        +resolve(type, parkingId)
        +activeAlerts() List~AlertDto~
    }
    class UserStore {
        +login(user, pass) UserInfo
        +requireValidToken(token) String
        +requireAdmin(token) String
    }
    class RmiParkingServiceImpl {
        implements ParkingService
    }
    class ParkingService {
        <<interface Remote>>
        +login()
        +getParkings()
        +searchParkings()
        +reservePlace()
        +reserveSpecificPlace()
        +cancelReservation()
        +confirmArrival()
        +releasePlace()
        +getReservations()
        +getHistory()
        +getActiveAlerts()
        +exportHistoryCsv()
        +exportStatisticsCsv()
    }
    class ClientMain
    class ClientController {
        -service : ParkingService
        +login()
        +refreshAll()
        +reserve()
        +search()
        +exportCsv()
    }
    class ClientModel {
        +parkings : List~ParkingStatusDto~
        +reservations : List~ReservationDto~
        +history : List~HistoryEntryDto~
        +alerts : List~AlertDto~
    }
    class MainFrame
    class DashboardPanel
    class ReservationsPanel
    class HistoryPanel
    class AlertsPanel
    class ScenarioTest

    ParkingAgent ..> AgentConfig
    ParkingAgent ..> AgentState
    ParkingAgent ..> SimulationThread
    ParkingAgent ..> UdpStateSender
    ParkingAgent ..> TcpEventLink
    ParkingAgent ..> OutageSimulator
    SimulationThread ..> AgentState
    UdpStateSender ..> AgentState
    TcpEventLink ..> AgentState

    ServerMain ..> ServerConfig
    ServerMain ..> ParkingRegistry
    ServerMain ..> UdpReceiverThread
    ServerMain ..> TcpAcceptorThread
    ServerMain ..> InactivityMonitor
    ServerMain ..> RmiParkingServiceImpl
    TcpAcceptorThread ..> TcpAgentHandler
    TcpAgentHandler ..> ParkingRegistry
    UdpReceiverThread ..> ParkingRegistry
    InactivityMonitor ..> ParkingRegistry
    ParkingRegistry o-- ParkingRecord
    ParkingRegistry o-- Reservation
    ParkingRegistry o-- HistoryLog
    ParkingRegistry o-- AlertBoard
    ParkingRecord o-- Reservation
    RmiParkingServiceImpl ..|> ParkingService
    RmiParkingServiceImpl ..> ParkingRegistry
    RmiParkingServiceImpl ..> UserStore
    ClientMain ..> ClientController
    ClientMain ..> MainFrame
    ClientController ..> ParkingService
    ClientController o-- ClientModel
    MainFrame o-- DashboardPanel
    MainFrame o-- ReservationsPanel
    MainFrame o-- HistoryPanel
    MainFrame o-- AlertsPanel
    DashboardPanel ..> ClientModel
    ScenarioTest ..> ParkingService
```

DTO serialisables transportes par RMI: `ParkingStatusDto`, `ReservationDto`,
`HistoryEntryDto`, `AlertDto`, `UserInfo`. Les exceptions metier voyagent via
`ParkingServiceException` (serialisable).

## 4. Protocole applicatif

### 4.1 Trame d'etat UDP (agent -> serveur, periodique)

```json
{
  "type": "STATE",
  "parkingId": "PARKING_01",
  "totalPlaces": 40,
  "occupiedPlaces": 17,
  "availablePlaces": 21,
  "reservedPlaces": 2,
  "occupiedIds": ["P001", "P004"],
  "timestamp": "2026-12-19T10:30:00"
}
```

`occupiedIds` transporte la liste des places occupees (simulation + places gerees par des
reservations arrivees): le serveur reconstruit ainsi l'etat de chaque place sans recevoir
une trame par capteur. Un message `{"type":"BYE","parkingId":...}` est envoye a l'arret
propre de l'agent pour une detection immediate.

### 4.2 Messages TCP

Agent -> serveur (lignes JSON sur une connexion persistante):

```json
{"type":"REGISTER","parkingId":"PARKING_01","name":"Parking Centre-Ville","city":"Casablanca","totalPlaces":40}
{"type":"EVENT","parkingId":"PARKING_03","eventType":"FULL","message":"Occupation complete du parking","timestamp":"..."}
```

Serveur -> agent (meme socket, sens retour):

```json
{"type":"CMD","action":"RESERVE_PLACE","placeId":"P012"}
{"type":"CMD","action":"OCCUPY_PLACE","placeId":"P012"}
{"type":"CMD","action":"FREE_PLACE","placeId":"P012"}
{"type":"CMD","action":"SYNC","reservedPlaces":["P012"]}
```

Le message `SYNC` est emis a chaque (re)enregistrement d'un agent afin de resynchroniser
les places reservees apres une deconnexion: le model serveur reste coherent meme si des
commandes ont ete perdues pendant une coupure.

## 5. Mecanismes de communication

### 5.1 UDP (etats periodiques)

- Agent: `UdpStateSender` (thread dedie) possede un `DatagramSocket` non connecte et envoie
  un `DatagramPacket` toutes les `state.interval.ms` millisecondes vers le serveur.
- Serveur: `UdpReceiverThread` boucle bloquante `receive()` sur un `DatagramSocket` lie au
  port configure; chaque trame est parsee puis appliquee au registre.
- Choix justifie: l'etat est une donnee redondante periodique, la perte occasionnelle d'une
  trame est sans consequence (la suivante corrige l'etat); UDP minimise la charge pour un
  flux capteur.

### 5.2 TCP (evenements, identification, commandes)

- Agent: `TcpEventLink` maintient une connexion persistante; il s'identifie par
  `REGISTER`, consomme une `BlockingQueue` d'evenements produite par le thread de
  simulation, et un thread lecteur dedie applique les commandes `CMD`. La fermeture du
  canal par le serveur (redemarrage) est detectee par la mort du thread lecteur et par
  `PrintWriter.checkError()`: l'agent referme alors la socket, se reconnecte et renvoie
  `REGISTER`, ce qui declenche un `SYNC` de resynchronisation. Les evenements produits
  pendant une coupure simulee restent dans la file et sont transmis au retablissement.
- Serveur: `TcpAcceptorThread` accepte les connexions dans une boucle et cree un
  `TcpAgentHandler` par agent (thread dedie): plusieurs agents simultanes sont pris en
  charge. Le `PrintWriter` de la connexion sert de canal retour pour les commandes de
  reservation; il est memorise dans le `ParkingRecord`.
- Reconnexion: si la connexion initiale echoue ou si le lien meurt, l'agent retente la
  connexion toutes les 3 s (300 ms apres une fermeture detectee) et se reenregistre.
- Choix justifie: les evenements (occupation complete, liberation, anomalie, maintenance)
  et les commandes de reservation ne doivent pas etre perdus; TCP apporte la fiabilite,
  l'ordonnancement et un canal bidirectionnel.

### 5.3 Java RMI (services)

- Serveur: `RmiParkingServiceImpl` (sous-classe de `UnicastRemoteObject`) implemente
  `ParkingService` (interface `Remote` partagee dans le module commun). Le registre RMI est
  cree par `LocateRegistry.createRegistry(port)` et le service publie par
  `rebind("ParkingService", service)`.
- Clients: `LocateRegistry.getRegistry(hote, port)` puis `lookup("ParkingService")`;
  l'interface Swing et le client de tests consomment les memes methodes (login/roles,
  consultations, reservations, historique, alertes, statistiques, exports CSV).
- Les appels distants transportent des DTO serialisables; les erreurs metier voyagent par
  `ParkingServiceException`, les erreurs reseau par `RemoteException`.

## 6. Gestion des threads

| Thread | Classe | Role |
|---|---|---|
| Simulation capteurs | `agent.SimulationThread` | Arrivees/departs aleatoires, emission des evenements dans la file TCP |
| Emission UDP | `agent.UdpStateSender` | Envoi periodique des trames d'etat (suspendu pendant une coupure simulee) |
| Lien TCP ecriture | `agent.TcpEventLink` | Connexion, REGISTER, envoi des evenements |
| Lien TCP lecture | thread interne de `TcpEventLink` | Reception et application des commandes serveur |
| Simulateur de coupure | `agent.OutageSimulator` | Bascule `communicationEnabled` pour tester l'inactivite |
| Reception UDP | `server.UdpReceiverThread` | Boucle `receive()` et application des etats |
| Accepteur TCP | `server.TcpAcceptorThread` | Accept() et creation d'un handler par agent |
| Handler TCP | `server.TcpAgentHandler` | Lecture REGISTER/EVENT, ecriture des commandes |
| Moniteur d'inactivite | `server.InactivityMonitor` | Verifie periodicement `lastSeenMs` de chaque parking |
| RMI | runtime JRMP | Threads generes par le transport pour chaque appel distant |
| EDT + SwingWorker | `client.controller.ClientController` | Rafraichissements et actions hors du thread Swing |

Coherence des donnees partagees:

- Cote agent, `AgentState` expose des methodes synchronisees: le thread de simulation, le
  thread UDP (snapshot d'etat) et le thread lecteur TCP (commandes) ne corrompent jamais
  les structures de places.
- Cote serveur, chaque `ParkingRecord` est un moniteur: toutes les operations d'etat
  (application UDP, evenements TCP, reservations RMI) synchronisent sur l'enregistrement.
  Les reservations attribuent une place et creent l'entree dans la meme section critique,
  ce qui rend impossible l'attribution simultanee d'une meme place a deux utilisateurs.
  Les collections globales (`parkings`, `reservationsById`, jetons) sont concurrentes
  (`ConcurrentHashMap`).

## 7. Diagrammes de sequence

### 7.1 Identification puis flux periodique (TCP + UDP)

```mermaid
sequenceDiagram
    participant A as Agent PARKING_01
    participant T as Thread TCP serveur
    participant U as Thread UDP serveur
    participant R as Registre parkings

    A->>T: REGISTER (parkingId, nom, ville, totalPlaces)
    T->>R: registerAgent(...)
    R-->>A: CMD SYNC (reservedPlaces)
    loop toutes les state.interval.ms
        A->>U: UDP STATE (occupees, reservees, disponible, occupiedIds)
        U->>R: applyAgentMessage(...)
        R->>R: mise a jour places, lastSeen, alertes de seuil
    end
    loop a chaque evenement important
        A->>T: EVENT (FULL / AVAILABLE / ANOMALY / MAINTENANCE)
        T->>R: applyAgentEvent(...)
        R->>R: alerte + historique
    end
```

### 7.2 Reservation via l'interface (RMI + commande TCP)

```mermaid
sequenceDiagram
    participant I as Interface Swing (MVC)
    participant S as ParkingService (RMI)
    participant R as Registre parkings
    participant A as Agent PARKING_01

    I->>S: reservePlace(token, "PARKING_01")
    S->>S: verification token et role
    S->>R: reserve(user, parkingId, placeId)
    Note over R: section critique (synchronized sur ParkingRecord)
    R->>R: choix place libre, place -> RESERVED, creation reservation
    R->>A: CMD RESERVE_PLACE (placeId)
    R-->>S: ReservationDto
    S-->>I: ReservationDto (place, identifiant, statut ACTIVE)
    I->>S: confirmArrival(token, reservationId)
    S->>R: confirmArrival(...)
    R->>A: CMD OCCUPY_PLACE (placeId)
    I->>S: releasePlace(token, reservationId)
    S->>R: releasePlace(...)
    R->>A: CMD FREE_PLACE (placeId)
    Note over R: place -> FREE, reservation -> COMPLETED, historique
```

### 7.3 Detection d'un agent inactif (coupure simulee)

```mermaid
sequenceDiagram
    participant A as Agent PARKING_03
    participant U as Thread UDP serveur
    participant M as Moniteur d'inactivite
    participant R as Registre parkings
    participant I as Interface Swing

    Note over A: OutageSimulator: communicationEnabled = false
    A--xU: plus de trame STATE
    loop toutes les monitor.interval.ms
        M->>R: detectInactiveAgents()
        Note over R: now - lastSeenMs > timeout
    end
    R->>R: online = false, alerte AGENT_OFFLINE, historique
    I->>I: tableau de bord: statut OFFLINE + bandeau d'alerte
    Note over A: communication retablie
    A->>U: UDP STATE
    U->>R: applyAgentMessage(...)
    R->>R: online = true, resolution alerte, historique AGENT_ONLINE
```

### 7.4 Concurrence sur une meme place

```mermaid
sequenceDiagram
    participant U1 as Utilisateur 1 (thread RMI)
    participant U2 as Utilisateur 2 (thread RMI)
    participant R as Registre parkings

    par
        U1->>R: reserve(user1, PARKING_01, null)
        R->>R: verrou ParkingRecord pris
        R-->>U1: place P012 reservee
    and
        U2->>R: reserve(user2, PARKING_01, "P012")
        R->>R: attend le verrou
        R-->>U2: ParkingServiceException: place deja reservee
    end
    Note over R: un seul thread a la fois dans la section critique: aucune double attribution
```

## 8. Model de donnees des places

- Un parking possede `totalPlaces` placees identifiees `P001..Pnnn`.
- Etat serveur d'une place: `FREE`, `RESERVED` (reservation active), `OCCUPIED`
  (capteur occupe ou vehicule d'une reservation arrivee).
- Sources de verite: le flux UDP fournit l'occupation capteur (`occupiedIds`), le registre
  conserve les places gerees par reservation (`managed`). Les disponibilites sont
  recalculees comme `total - occupees - reservees`.
- La reservation suit le cycle `ACTIVE -> IN_USE -> COMPLETED` (arrivee puis depart) ou
  `ACTIVE -> CANCELLED` (annulation). Annulation, confirmation d'arrivee et liberation
  exigent le proprietaire de la reservation ou un administrateur; une reservation est
  refusee dans un parking dont l'agent est `OFFLINE`.

## 9. Alertes, historique, statistiques

- Alerte de seuil: quand `occupees / total >= server.alert.occupancy.threshold` (80% en
  demonstration, 70% en test), une alerte `OCCUPANCY_THRESHOLD` est activee puis
  automatiquement resolue quand le taux repasse sous le seuil.
- Parking complet: alerte `PARKING_FULL` lors de l'evenement TCP `FULL` ou du calcul
  serveur, resolue a la liberation. Une seule alerte active par type et par parking
  existe a la fois (`AlertBoard.raise` ignore les doublons actifs).
- Agent indisponible: alerte `AGENT_OFFLINE` au depassement du timeout, resolue au retour
  des messages.
- Anomalies capteur: alerte `ANOMALY` expiree apres 60 s.
- Historique: chaque enregistrement, evenement, reservation, arrivee, depart, annulation,
  alerte et detection d'inactivite est journalise (memoire bornee + fichier
  `logs/history.log`). Les exports CSV produisent l'historique complet et les statistiques
  par parking (taux d'occupation, statut agent).

## 10. Securite et roles

- Mots de passe stockes en SHA-256 dans `config/users.properties` avec le role
  (`admin=hash:ADMIN`, `user1=hash:USER`). Les identifiants et jetons nuls ou vides sont
  refuses par une erreur metier (jamais par une exception technique).
- Chaque appel RMI exige un jeton de session delivre par `login`; les exports CSV exigent
  le role ADMIN; un utilisateur ne consulte que ses propres reservations et ne peut
  annuler, confirmer ou liberer que les siennes (un administrateur reste habilite sur
  toutes).
- Le jeton est un UUID conserve cote serveur dans une table concurrente.

## 11. Choix techniques assumes

- Swing plutot que JavaFX: inclus dans le JDK, aucune dependance, recommande par le sujet
  pour l'option Desktop; RMI est le canal d'acces principal, comme impose.
- JSON implemente dans le module commun (ecriture + parseur recursif complet) pour ne
  dependre d'aucune bibliotheque et rester demonstrable hors ligne.
- MVC strict cote client: `ClientModel` (cache + notifications), `ClientController`
  (appels RMI via SwingWorker), vues Swing passives qui s'abonnent au modele.
- Synchronisation par enregistrement de parking plutot que verrou global: les parkings
  independants restent servis en parallele, seule la coherence d'un parking est serialisee.
- Extensibilite: l'interface `ParkingService` est le point d'ancrage d'une future API REST
  (option Web) et le protocole JSON est deja autonome.

## 12. Limites connues

- Persistances en fichier plat (historique, utilisateurs) volontairement simples; les
  reservations restent en memoire et disparaissent a l'arret du serveur.
- Jetons sans expiration automatique (deconnexion = fermeture du client).
- Apres le redemarrage d'un agent, le `SYNC` presente localement les places occupees par
  reservation comme reservees dans l'etat de l'agent; le serveur conserve l'etat correct.
- RMI sans TLS et hachages de mots de passe non sales (reseau local de confiance).
- Pas d'ecran de gestion des comptes.
- L'interface Swing interroge par rafraichissement periodique (4 s); une extension
  naturelle est une notification poussee (RMI callbacks ou WebSocket).

## 13. Build, tests et verification

- Build Maven multi-modules: `mvn clean test` (suite unitaire JUnit 5, 110 tests) puis
  `mvn clean package` (jars par module et distribution client autonome
  `app/target/parking-app.jar`, modules `client` + `common` uniquement).
- Campagne RMI de bout en bout: `scripts/run-scenarios.sh` (23 verifications, 0 echec),
  executee depuis les classpaths Maven des modules serveur, agent et scenario.
