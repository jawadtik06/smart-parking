package com.parking.server;

import com.parking.common.Protocol;
import com.parking.common.remote.ParkingService;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Point d'entree du serveur central.
 * Usage: java com.parking.server.ServerMain config/server.properties
 */
public final class ServerMain {

    public static void main(String[] args) throws Exception {
        String configPath = args.length > 0 ? args[0] : "config/server.properties";
        ServerConfig config = ServerConfig.load(configPath);

        System.out.printf("Serveur central - UDP:%d TCP:%d RMI:%d%n",
                config.udpPort, config.tcpPort, config.rmiPort);
        System.out.printf("Seuil d'alerte: %.0f%% - Timeout inactivite: %d ms%n",
                config.occupancyAlertThreshold * 100, config.inactivityTimeoutMs);

        ParkingRegistry registry = new ParkingRegistry(config);
        UserStore users = new UserStore(config.usersFile);

        UdpReceiverThread udp = new UdpReceiverThread(registry, config.udpPort);
        TcpAcceptorThread tcp = new TcpAcceptorThread(registry, config.tcpPort);
        InactivityMonitor monitor = new InactivityMonitor(registry, config.monitorIntervalMs);

        udp.start();
        tcp.start();
        monitor.start();

        ParkingService service = new RmiParkingServiceImpl(registry, users);
        Registry rmiRegistry = LocateRegistry.createRegistry(config.rmiPort);
        rmiRegistry.rebind(Protocol.RMI_SERVICE_NAME, service);
        System.out.println("Service RMI publie: rmi://localhost:" + config.rmiPort + "/" + Protocol.RMI_SERVICE_NAME);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            udp.shutdown();
            tcp.shutdown();
            monitor.shutdown();
            System.out.println("Serveur central arrete.");
        }));

        Thread.currentThread().join();
    }
}
