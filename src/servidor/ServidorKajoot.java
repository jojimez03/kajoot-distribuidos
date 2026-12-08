package servidor;

import java.io.IOException;
import java.net.*;
import java.util.concurrent.Executors;
import java.util.List;
import java.util.concurrent.ExecutorService;


import comun.Protocolo;

/** 
 * Punto de entrada del servidor. Carga las preguntas, crea la partida y acepta conexiones.
 * Le da a cada jugador su propio hilo AtenderJugador.
 */
public class ServidorKajoot {
    
    private static Partida abierta;
    private static List<Pregunta> preguntas;
    private static ExecutorService pool;
    private static int numPartidas=0;

    // Crea una partida vacía y se queda esperando el start
    private static void abrirNueva() {
        numPartidas++;
        abierta = new Partida(preguntas, numPartidas);
        pool.execute(abierta);
        System.out.println("[Partida " + numPartidas + "] Abierta: esperando jugadores");
    }

    // La llama AtenderJugador: mete al jugador en la abierta y le dice en cuál está
    public static synchronized Partida unir(Jugador j) {
        abierta.unirse(j);
        return abierta;
    }

    // La llama ConsolaHost con "start": arranca la abierta y abre otra
    public static synchronized void empezar() {
        if (abierta.getNumJugadores() == 0) {
            System.out.println("[Partida " + numPartidas + "] No hay jugadores todavía");
            return;
        }
        abierta.empezar();
        abrirNueva();
    }

    public static void main(String[] args){

        try(ServerSocket ss = new ServerSocket(Protocolo.PUERTO)){
            pool = Executors.newCachedThreadPool();
            System.out.println("Servidor escuchando en el puerto " + Protocolo.PUERTO);

            // Scanner teclado = new Scanner(System.in);
            // System.out.print("¿Cuántos jugadores? ");
            // int numJugadores = teclado.nextInt();

            // List<Pregunta> preguntas;
            try {
                preguntas = new BancoPreguntas("datos/preguntas.xml").cargar();
            } catch (Exception e) {
                System.out.println("No se pudieron cargar las preguntas: " + e.getMessage());
                return;
            }
            System.out.println("Cargadas " + preguntas.size() + " preguntas");

            abrirNueva();                       // primera partida, esperando el start
            pool.execute(new ConsolaHost());    // hilo que lee el "start" del host
            
            while(true){
                // los jugadores entran aqui y se unen a la partida
                try{
                    Socket cliente = ss.accept();
                    Jugador jugador = new Jugador(cliente);
                    
                    pool.execute(new AtenderJugador(jugador));

                    System.out.println("Nueva conexion desde " + cliente.getInetAddress());

                }catch(IOException e){
                    System.out.println("Error con un cliente ");
                    e.printStackTrace();
                }
            }



        }catch(IOException e){
            System.out.println("No se puede abrir el ServerSocket");
            e.printStackTrace();
        }

    }

}
