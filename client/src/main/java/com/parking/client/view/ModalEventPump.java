package com.parking.client.view;

import java.awt.ActiveEvent;
import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.EventQueue;
import java.awt.MenuComponent;
import java.awt.Toolkit;
import java.util.function.BooleanSupplier;

/**
 * Pompage d'evenements manuel partage par LoginDialog et ConnectionDialog.
 *
 * Sous XWayland/WSLg, les JDialog modaux ne recoivent pas toujours le focus
 * clavier; les deux fenetres d'authentification sont donc des JFrame non
 * modaux, et c'est cette boucle qui bloque jusqu'a la decision de
 * l'utilisateur (equivalent du comportement modal de JDialog.show).
 *
 * Doit etre appelee depuis le thread EDT: la boucle extrait et distribue
 * elle-meme les evenements de la file systeme.
 */
final class ModalEventPump {

    private ModalEventPump() {
    }

    /** Pompe la file d'evenements jusqu'a ce que {@code decided} devienne vrai. */
    static void pump(BooleanSupplier decided) {
        EventQueue eq = Toolkit.getDefaultToolkit().getSystemEventQueue();
        while (!decided.getAsBoolean()) {
            try {
                AWTEvent event = eq.getNextEvent();
                Object source = event.getSource();
                if (event instanceof ActiveEvent ae) {
                    ae.dispatch();
                } else if (source instanceof Component c) {
                    c.dispatchEvent(event);
                } else if (source instanceof MenuComponent mc) {
                    mc.dispatchEvent(event);
                }
            } catch (Exception ignored) {
                // une exception dans un gestionnaire ne doit pas stopper la boucle
            }
        }
    }
}
