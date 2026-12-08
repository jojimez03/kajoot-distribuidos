package servidor;

import java.io.IOException;
import java.net.*;
import java.util.concurrent.Executors;
import java.util.List;
import java.util.concurrent.ExecutorService;


import comun.Protocolo;

/**
 * Punto de entrada del servidor. Carga las preguntas, abre la primera partida y acepta conexiones,
 * dando a cada jugador su propio hilo AtenderJugador.
 * Además lleva la partida "abierta" (la sala de espera): cuando el host la arranca con "start",
 * se abre otra para los siguientes. Así el servidor no muere tras una partida
 * y puede haber varias partidas jugándose a la vez.
 */
public class ServidorKajoot {
    
    // static: solo hay un servidor, y así AtenderJugador y ConsolaHost
    // pueden llamar a unir() y empezar() sin necesitar un objeto
    private static Partida abierta;
    private static List<Pregunta> preguntas;
    private static ExecutorService pool;
    private static int numPartidas=0;

    /**
     * Crea una partida vacía, la lanza en su hilo y la deja como la abierta.
     * Pre: pool y preguntas ya están inicializados.
     * Post: hay una partida nueva esperando el "start".
     */
    private static void abrirNueva() {
        numPartidas++;
        abierta = new Partida(preguntas, numPartidas);
        pool.execute(abierta);
        System.out.println("[Partida " + numPartidas + "] Abierta: esperando jugadores");
    }

    /**
     * La llama AtenderJugador: mete al jugador en la partida abierta.
     * Pre: el jugador ya tiene nombre.
     * Post: devuelve la partida en la que ha entrado.
     */
    public static synchronized Partida unir(Jugador j) {
        // synchronized para que unir y empezar no se ejecuten a la vez
        abierta.unirse(j);
        return abierta;
    }

    /**
     * La llama ConsolaHost con "start": arranca la partida abierta y abre otra.
     * Pre: ninguna.
     * Post: si había jugadores, esa partida empieza y hay una nueva abierta;
     *       si no, no cambia nada.
     */
    public static synchronized void empezar() {
        if (abierta.getNumJugadores() == 0) {
            System.out.println("[Partida " + numPartidas + "] No hay jugadores todavía");
            return;
        }
        abierta.empezar();
        abrirNueva();
    }

    /**
     * Arranca el servidor.
     * Pre: existe datos/preguntas.xml (se ejecuta desde la raíz del proyecto) y el puerto está libre.
     * Post: no termina nunca (bucle de accept), salvo si no se pueden cargar las preguntas o abrir el puerto.
     */
    public static void main(String[] args){

        try(ServerSocket ss = new ServerSocket(Protocolo.PUERTO)){
            pool = Executors.newCachedThreadPool();
            System.out.println("Servidor escuchando en el puerto " + Protocolo.PUERTO);

            // cargo las preguntas
            try {
                preguntas = new BancoPreguntas("datos/preguntas.xml").cargar();
            } catch (Exception e) {
                System.out.println("No se pudieron cargar las preguntas: " + e.getMessage());
                return;
            }
            System.out.println("Cargadas " + preguntas.size() + " preguntas");


            abrirNueva();                       // primera partida, esperando el start
            pool.execute(new ConsolaHost());    // hilo que lee el "start" del host
            
            // cada conexion nueva va a su propio hilo AtenderJugador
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
