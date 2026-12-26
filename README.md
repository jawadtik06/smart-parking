# Systeme de gestion intelligente de parkings (projet Multi-threading et Programmation Reseaux)

Plateforme distribuee Java composee d'agents de parking simules, d'un serveur central
et d'une interface Desktop Swing. Communications: **UDP** (etats periodiques),
**TCP** (evenements et commandes de reservation), **Java RMI** (services consommes
par l'interface et par le client de test). Build: **Apache Maven** (multi-modules,
JUnit 5 pour les tests unitaires).

## Arborescence

```
smart-parking/
├── common/      Modele partage: DTO serialisables, interface RMI, utilitaire JSON, protocole
├── agent/        Agent par parking: simulation capteurs + threads UDP/TCP + coupures simulees
├── server/       Serveur central: UDP, TCP multi-agents, registre des parkings, reservations,
│                 alertes, historique, moniteur d'inactivite, publication RMI
├── client/       Interface Desktop Swing (MVC) consommant les services RMI
├── scenario/     Client Java dedie: campagne de tests automatiques des services RMI
├── app/          Distribution client autonome: jar executable parking-app.jar (client + common)
├── config/       server.properties, users.properties, agent-0X.properties (+ variantes test)
├── scripts/      start-server.sh, start-agent.sh, start-all-agents.sh,
│                 start-client.sh, run-scenarios.sh
└── docs/         Guide d'installation/utilisation, documentation technique, scenarios de tests
```

## Build et tests avec Maven

```bash
cd smart-parking
mvn clean test      # compile tous les modules et execute la suite unitaire JUnit 5
mvn clean package   # tests + jars par module + jar autonome app/target/parking-app.jar
```

La suite unitaire couvre les modules `common` (parseur JSON, protocole, DTO),
`server` (registre et reservations concurrentes, alertes sans doublon, historique,
utilisateurs et jetons, threads UDP/TCP reeles, couche RMI), `agent` (etat local,
commandes serveur, trame UDP, lien TCP avec reconnexion) et `client` (modele MVC,
controleur avec service factice, traduction des erreurs, normalisation des places).

## Lancement de la demonstration

```bash
mvn clean package
java -jar app/target/parking-app.jar                     # client Desktop (localhost:1099)
java -jar app/target/parking-app.jar mon-hote 1109        # client vers un serveur distant
# Sous WSLg, preferer le lanceur qui force XWayland et les options de rendu Swing :
bash scripts/start-client.sh

# Serveur, agents et client de scenarios: sorties Maven des modules concernes.
java -cp common/target/classes:server/target/classes com.parking.server.ServerMain config/server.properties
java -cp common/target/classes:agent/target/classes com.parking.agent.ParkingAgent config/agent-01.properties
java -cp common/target/classes:scenario/target/classes com.parking.scenario.ScenarioTest localhost 1099
bash scripts/start-server.sh    # terminal 1: serveur central (UDP 6000, TCP 6001, RMI 1099)
bash scripts/start-agent.sh config/agent-01.properties   # terminal 2
bash scripts/start-agent.sh config/agent-02.properties   # terminal 3
bash scripts/start-agent.sh config/agent-03.properties   # terminal 4 (coupures simulees)
bash scripts/start-client.sh   # terminal 5: interface Swing (admin/admin123 ou user1/user123)
```

Le jar `app/target/parking-app.jar` est la distribution destinee aux utilisateurs:
il ne contient que les modules `client` et `common` (interface Swing + modele partage);
le serveur, les agents et le client de scenarios ne sont pas embarques et se lancent
depuis les classpaths Maven ci-dessus.

## Campagnes de tests

```bash
mvn clean test                # 110 tests unitaires JUnit 5 (common, server, agent, client, scenario)
bash scripts/run-scenarios.sh # campagne RMI de bout en bout (12 scenarios, serveur dedie 6100/6101/1109)
```

Comptes de demonstration: `admin / admin123` (ADMIN), `user1 / user123` (USER).

## Corrections appliquees (documentation technique, chapitre Bilan)

- **Droits sur une reservation**: `cancelReservation`, `confirmArrival` et `releasePlace`
  exigent le proprietaire ou un administrateur (`ParkingServiceException` sinon).
- **Reconnexion TCP de l'agent**: la mort du canal (serveur redemarre) est detectee via le
  thread lecteur et `PrintWriter.checkError()`; l'agent se reconnecte et renvoie `REGISTER`,
  puis recoit un `SYNC` de resynchronisation.
- **Alertes sans doublon**: `AlertBoard.raise` ignore une alerte active de meme type pour un
  meme parking (le cas `PARKING_FULL` double est couvert par un test).
- **Evenements conserves pendant une coupure**: les evenements mis en file pendant une coupure
  simulee sont reemis au retablissement du lien, au lieu d'etre perdus.
- **Reservation refusee si l'agent est hors ligne** (`ParkingServiceException` explicite).
- **Robustesse**: `UserStore` refuse proprement identifiants et jetons nuls ou vides (plus de
  `NullPointerException` sur `ConcurrentHashMap`); comparaisons d'alertes sures pour les
  champs absents.

## Posture de securite

Les communications RMI s'appuient sur JRMP sans couche TLS: les identifiants de
connexion et le jeton de session circulent en clair sur le reseau. Cette posture
est assumee pour un usage de demonstration sur un reseau local de confiance
(campus/VM). Pour un deploiement reel, brancher des `RMIClientSocketFactory` /
`RMIServerSocketFactory` basees sur SSL, saler les hachages de mots de passe et
faire expirer les jetons de session.

## Points cles

- Agents multi-threads: simulation capteurs, emission UDP, lien TCP reconnectable, simulateur de coupures.
- Serveur concurrent: un thread par socket TCP agent, thread UDP, moniteur d'inactivite.
- Reservations protegees par synchronisation par enregistrement de parking: aucune double
  attribution de place (verifiee par tests unitaires concurrents et par le scenario RMI).
- Alertes configurables (seuil d'occupation, parking complet) sans doublon actif, detection
  d'agents inactifs, historique journalise et export CSV reserve a l'administrateur,
  recherche/filtrage, roles ADMIN/USER avec droits de proprietaire sur les reservations.
