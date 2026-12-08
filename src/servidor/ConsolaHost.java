package servidor;

import java.util.Scanner;

/**
 * Hilo que lee la consola del servidor. Cuando el host escribe "start", arranca la partida con los jugadores que haya.
 * Va en un hilo aparte porque el main está bloqueado en accept().
 */
public class ConsolaHost implements Runnable {
    
    /**
     * Lee lo que escribe el host y, si es "start", arranca la partida abierta.
     * Pre: ServidorKajoot ya ha abierto la primera partida.
     * Post: no termina nunca; vive mientras viva el servidor.
     */
    @Override
    public void run() {
        // el Scanner no se cierra porque se cerraria System.in y no se podria leer mas por consola
        Scanner teclado = new Scanner(System.in);
        System.out.println("Escribe \"start\" para empezar la partida");

        while (true) {
            String linea = teclado.nextLine().trim();
            if (linea.equalsIgnoreCase("start")) {
                ServidorKajoot.empezar();
            }else{
                System.out.println("Comando desconocido. Escribe 'start' para comenzar la partida");
            }
        }
    }
}
