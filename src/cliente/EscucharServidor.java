package cliente;

import java.io.*;

import comun.Protocolo;

/** 
 * Hilo del cliente desde el que lee todo lo que manda el servidor y lo muestra.
 * No toca el teclado por lo que nunca se queda bloqueado esperando al jugador.
 */
public class EscucharServidor implements Runnable {


    private BufferedReader entrada;
    private int preguntaActual = 0;

    /**
     * Crea el hilo que escuchara servidor
     * Pre: entrada es la del socket ya conectado y nadie mas va a leer de ella.
     * Post: el hilo esta lilsto para arrancar con start().
     */
    public EscucharServidor(BufferedReader entrada){
        this.entrada=entrada;
    }

    // synchronized en los dos: los usan dos hilos distintos (este y el main).
    // Sin esto, el main podría no ver el número nuevo y responder con el de la pregunta anterior.

    /** Devuelve el número de la pregunta en juego (0 si aún no ha llegado ninguna). */
    public synchronized int getPreguntaActual() { return preguntaActual; }
    /** Guarda el numero de la regunta que acaba de llegar */
    private synchronized void setPreguntaActual(int n) { preguntaActual = n; }


    /**
     * Lee los mensajes del servidor sin parar y los muestra según su tipo.
     * Pre: el jugador ya ha entrado en la partida (el OK lo ha leído el main).
     * Post: termina el programa entero (System.exit) al recibir FIN o si se pierde la conexión con el servidor.
     */
    public void run(){
        try {
            String linea;
            while((linea=entrada.readLine())!=null){
                String[] campos = Protocolo.partir(linea);

                switch (campos[0]) {
                    case Protocolo.PREGUNTA:
                        // PREGUNTA|n|total|enunciado|A|B|C|D
                        // Se guarda el número para que el main sepa a qué pregunta responde
                        setPreguntaActual(Integer.parseInt(campos[1]));
                        System.out.println();
                        System.out.println("Pregunta " + campos[1] + "/" + campos[2] + ": " + campos[3]);
                        System.out.println("  A) " + campos[4]);
                        System.out.println("  B) " + campos[5]);
                        System.out.println("  C) " + campos[6]);
                        System.out.println("  D) " + campos[7]);

                        break;
                    case Protocolo.RESULTADO:
                        // RESULTADO|ACIERTO, RESULTADO|FALLO o RESULTADO|TIEMPO
                        if (campos[1].equals("ACIERTO")) {
                            System.out.println("¡Correcto!");
                        } else if (campos[1].equals("FALLO")) {
                            System.out.println("Incorrecto");
                        } else {
                            System.out.println("Se acabó el tiempo");
                        }
                        break;

                    case Protocolo.RANKING:
                        // RANKING|Jon:3|Ana:2
                        System.out.println("--- Ranking ---");
                        for (int i = 1; i < campos.length; i++) {
                            System.out.println("  " + i + ". " + campos[i]);
                        }
                        break;

                    case Protocolo.ERROR:
                        // ERROR|motivo
                        System.out.println("Error: " + campos[1]);
                        break;

                    case Protocolo.FIN:
                        // FIN|Jon:30|Ana:20
                        System.out.println();
                        System.out.println("=== FIN DE LA PARTIDA ===");
                        for (int i = 1; i < campos.length; i++) {
                            System.out.println("  " + i + ". " + campos[i]);
                        }
                        // como el main sigue bloqueando el teclado, con return el programa no terminaria, entonces exit.
                        System.exit(0);

                        break;
                    default:
                        break;
                }
            }
        } catch (IOException e) {
            System.out.println("Conexión perdida con el servidor");
        }
        // si el servidor se cae, tambien cierro parte del  cliente
        System.exit(0);
    
    }
    
}
