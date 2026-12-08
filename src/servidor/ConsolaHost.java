package servidor;

import java.util.Scanner;

/**
 * Hilo que lee la consola del servidor. Cuando el host escribe "start", arranca la partida con los jugadores que haya.
 * Va en un hilo aparte porque el main está bloqueado en accept().
 */
public class ConsolaHost implements Runnable {
    
    @Override
    public void run() {
        Scanner teclado = new Scanner(System.in);
        System.out.println("Escribe \"start\" para empezar la partida");

        while (true) {
            String linea = teclado.nextLine().trim();
            if (linea.equalsIgnoreCase("start")) {
                ServidorKajoot.empezar();
            }
        }
    }
}
