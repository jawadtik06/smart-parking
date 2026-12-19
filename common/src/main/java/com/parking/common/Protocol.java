package com.parking.common;

/** Constantes du protocole applicatif (types de messages, actions, ports par defaut). */
public final class Protocol {

    private Protocol() {
    }

    // Ports par defaut (surchargeables via les fichiers de configuration)
    public static final int DEFAULT_UDP_PORT = 6000;
    public static final int DEFAULT_TCP_PORT = 6001;
    public static final int DEFAULT_RMI_PORT = 1099;
    public static final String RMI_SERVICE_NAME = "ParkingService";

    // Types de messages agent -> serveur
    public static final String MSG_REGISTER = "REGISTER"; // TCP : identification du parking
    public static final String MSG_STATE = "STATE";       // UDP : etat periodique des capteurs
    public static final String MSG_EVENT = "EVENT";       // TCP : evenement important

    // Types d'evenements transmis par TCP
    public static final String EVT_FULL = "FULL";                 // occupation complete
    public static final String EVT_AVAILABLE = "AVAILABLE";       // liberation apres occupation complete
    public static final String EVT_ANOMALY = "ANOMALY";           // anomalie de capteur
    public static final String EVT_MAINTENANCE = "MAINTENANCE";   // evenement configure

    // Commandes serveur -> agent (TCP)
    public static final String CMD_RESERVE_PLACE = "RESERVE_PLACE";
    public static final String CMD_CANCEL_PLACE = "CANCEL_PLACE";
    public static final String CMD_OCCUPY_PLACE = "OCCUPY_PLACE";
    public static final String CMD_FREE_PLACE = "FREE_PLACE";
    public static final String CMD_SYNC = "SYNC";

    // Etats d'une place cote serveur
    public static final String PLACE_FREE = "FREE";
    public static final String PLACE_RESERVED = "RESERVED";
    public static final String PLACE_OCCUPIED = "OCCUPIED";

    // Statut de connexion d'un agent
    public static final String AGENT_ONLINE = "ONLINE";
    public static final String AGENT_OFFLINE = "OFFLINE";
}
