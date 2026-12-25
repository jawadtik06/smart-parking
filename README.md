# Systeme de gestion intelligente de parkings (projet Multi-threading et Programmation Reseaux)

Plateforme distribuee Java composee d'agents de parking simules, d'un serveur central
et d'une interface Desktop Swing. Communications: **UDP** (etats periodiques),
**TCP** (evenements et commandes de reservation), **Java RMI** (services consommes
par l'interface et par le client de test).

## Arborescence

```
smart-parking/
├── common/      Modele partage: DTO serialisables, interface RMI, utilitaire JSON, protocole
├── agent/       Agent par parking: simulation capteurs + threads UDP/TCP + coupures simulees
├── server/      Serveur central: UDP, TCP multi-agents, registre des parkings, reservations,
│                alertes, historique, moniteur d'inactivite, publication RMI
├── client/      Interface Desktop Swing (MVC) consommant les services RMI
├── scenario/    Client Java dedie: tests automatiques des services RMI
├── config/      server.properties, users.properties, agent-0X.properties (+ variantes test)
├── scripts/     build.sh, start-server.sh, start-agent.sh, start-all-agents.sh,
│                start-client.sh, run-scenarios.sh
└── docs/        Guide d'installation/utilisation, documentation technique, scenarios de tests
```

## Demarrage rapide

```bash
cd smart-parking
bash scripts/build.sh          # compilation (javac) de tous les modules
```

Le build produit, dans `build/jar/`, un jar par module (`parking-common.jar`,
`parking-server.jar`, ...) et un jar executable autonome regroupant tous les
modules: `parking-app.jar`.

```bash
java -jar build/jar/parking-app.jar                     # client Desktop (localhost:1099)
java -jar build/jar/parking-app.jar mon-hote 1109        # client vers un serveur distant
java -cp build/jar/parking-app.jar com.parking.server.ServerMain config/server.properties
java -cp build/jar/parking-app.jar com.parking.agent.ParkingAgent config/agent-01.properties
java -cp build/jar/parking-app.jar com.parking.scenario.ScenarioTest localhost 1099
bash scripts/start-server.sh    # terminal 1: serveur central (UDP 6000, TCP 6001, RMI 1099)
bash scripts/start-agent.sh config/agent-01.properties   # terminal 2
bash scripts/start-agent.sh config/agent-02.properties   # terminal 3
bash scripts/start-agent.sh config/agent-03.properties   # terminal 4 (coupures simulees)
bash scripts/start-client.sh   # terminal 5: interface Swing (admin/admin123 ou user1/user123)
```

Campagne de tests automatisee (serveur dedie sur UDP 6100 / TCP 6101 / RMI 1109) :

```bash
bash scripts/run-scenarios.sh
```

Comptes de demonstration: `admin / admin123` (ADMIN), `user1 / user123` (USER).

## Posture de securite

Les communications RMI s'appuient sur JRMP sans couche TLS: les identifiants de
connexion et le jeton de session circulent en clair sur le reseau. Cette posture
est assumee pour un usage de demonstration sur un reseau local de confiance
(campus/VM). Pour un deploiement reel, brancher des `RMIClientSocketFactory` /
`RMIServerSocketFactory` basees sur SSL.

## Points cles

- Agents multi-threads: simulation capteurs, emission UDP, lien TCP, simulateur de coupures.
- Serveur concurrent: un thread par socket TCP agent, thread UDP, moniteur d'inactivite.
- Reservations protegees par synchronisation par enregistrement de parking: aucune double
  attribution de place (verifie par 8 reservations simultanees).
- Alertes configurables (seuil d'occupation, parking complet), detection d'agents inactifs,
  historique journalise et export CSV, recherche/filtrage, roles ADMIN/USER.
