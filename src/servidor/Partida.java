package servidor;

import java.util.*;
import java.util.concurrent.CountDownLatch;

import comun.Protocolo;

/** 
 * Flujo de una Partida. Corre en su propio hilo: espera a que el host diga "start", manda cada pregunda a todos, 
 * espera respuestas (o que se acabe el tiempo limite) y manda el ranking.
 * Los hilos AtenderJugador y el Timer llaman a sus métodos desde fuera, por eso los que tocan el estado
 * de la ronda son syncronized (todos sobre el mismo cerrojo: this).
 */
public class Partida implements Runnable{

    // tiempo para responder cada pregunta
    private static final int SEGUNDOS = 20;

    private List<Pregunta> preguntas;
    private List<Jugador> jugadores;

    private CountDownLatch arranque;   // llega a 0 cuando el host escribe "start"
    private boolean empezada;          // true en cuanto el host la arranca
    private CountDownLatch respuestasRonda; // llega a 0 cuando han respondido todos

    // numero de la pregunta actual
    private int preguntaActual;

    // llevar el control de los jugadores que si han respondido
    private Set<Jugador> hanRespondido;

    private Timer timer;

    private int id; // numero partida, para mensajes del servidor

    /**
     * Crea una partida vacía.
     * Pre: preguntas no está vacía.
     * Post: la partida está lista para lanzarse en el pool; esperará el "start".
     */
    public Partida(List<Pregunta> preguntas, int id){
        this.preguntas=preguntas;
        this.arranque=new CountDownLatch(1);
        this.empezada=false;

        this.jugadores = new ArrayList<>();

        this.hanRespondido= new HashSet<>();
        this.timer = new Timer();
        this.id=id;
    }

    /**
     * Mete a un jugador en la partida.
     * Pre: se llama desde ServidorKajoot.unir (su cerrojo evita que choque con empezar).
     * Post: devuelve true si ha entrado, false si la partida ya había empezado.
     */
    public boolean unirse(Jugador j){
        if (empezada) {
            return false;
        }
        jugadores.add(j);
        return true;
    }

    /**
     * La arranca el host: los que estén dentro juegan, ya no entra nadie más.
     * Pre: hay al menos un jugador (lo comprueba ServidorKajoot).
     * Post: el hilo de la partida sale del await y empieza la primera pregunta.
     */
    public synchronized void empezar() {
        empezada = true;
        arranque.countDown();
    }

    /** Devuelve cuántos jugadores hay dentro (para no arrancar una partida vacía). */
    public synchronized int getNumJugadores() {
        return jugadores.size();
    }

    /**
     * El bucle del juego: espera el start, juega todas las preguntas y manda el ranking final.
     * Pre: se ejecuta en su propio hilo.
     * Post: todos los jugadores han recibido FIN y el hilo del Timer está parado.
     */
    public void run(){
        try{
            // espero a que el host diga start.
            arranque.await();
            mostrarConId("Empieza la partida con " + jugadores.size() + " jugadores");

            int numPreguntas=preguntas.size();
            this.preguntaActual=0;

            for(Pregunta p: preguntas){
                // preparar la ronda antes de enviar la pregunta. bajo el cerrojo, porque
                // registrarRespuesta y cerrarPorTiempo leen estas tres cosas desde otros hilos
                synchronized (this) {
                    preguntaActual++;
                    hanRespondido.clear();  // pregunta nueva --> todavia nadie ha respondido
                    respuestasRonda = new CountDownLatch(jugadores.size());
                }
                
                String mensajePreg = p.toMensaje(preguntaActual, numPreguntas);
                enviarATodos(mensajePreg);

                FinRonda tarea = new FinRonda(this, preguntaActual);
                timer.schedule(tarea, SEGUNDOS * 1000);  

                // esperar a que todos respondan o se acabe el tiempo
                respuestasRonda.await();
                tarea.cancel();

                enviarATodos(Protocolo.construir(Protocolo.RANKING, ranking()));
                Thread.sleep(3000); // tiempo para ver el ranking
            }

            String rankingFinal = ranking();
            enviarATodos(Protocolo.construir(Protocolo.FIN, rankingFinal));
            mostrarConId("Partida terminada: " + rankingFinal);
            timer.cancel(); // para el hilo del timer, si no se queda vivo para siempre.

        }catch (InterruptedException e){
            e.printStackTrace();
        }
    }

    /**
     * Manda el mismo mensaje a todos los jugadores de la partida.
     * Pre: la partida ha empezado.
     * Post: el mensaje se ha enviado a todos.
     */
    public void enviarATodos(String mensaje){
        for(Jugador j:jugadores){
            j.enviar(mensaje);
        }
    }

    /**
     * AtenderJugador la llama para registrar la respuesta de un jugador.
     * Aquí se corrige, suman puntos y se avisa al jugador.
     * Pre: ninguna (puede llegar en cualquier momento, también tarde o repetida).
     * Post: si es válida, el jugador recibe su RESULTADO y cuenta como respondido.
     */
    public synchronized void registrarRespuesta(Jugador j, int n, String letra){
         if (n != preguntaActual || !hanRespondido.add(j)) {
            return; // respuesta tardia o repetida
        }

        if (preguntas.get(n - 1).esCorrecta(letra)) {
            j.sumarPuntos(10);
            j.enviar(Protocolo.construir(Protocolo.RESULTADO, "ACIERTO"));
        } else {
            j.enviar(Protocolo.construir(Protocolo.RESULTADO, "FALLO"));
        }
         // después de enviar el resultado
        respuestasRonda.countDown();  
    }

    /**
     * Devuelve el ranking ordenado de más a menos puntos.
     * Pre: ninguna.
     * Post: la lista de jugadores no se modifica (se ordena una copia).
     */
    private String ranking(){
        List<Jugador> quedan = new ArrayList<>(jugadores); // copia
        String[] campos = new String[quedan.size()];

        // Ordenación por selección: cada vuelta saca al que más puntos tiene de los que quedan
        for(int i=0; i< campos.length; i++){
            Jugador mejor = quedan.get(0);
            for(Jugador j: quedan){
                if(j.getPuntos() > mejor.getPuntos()){
                    mejor=j;
                }
            }
            campos[i] = mejor.getNombre() + ":" + mejor.getPuntos();
            quedan.remove(mejor);
        }

        return String.join("|", campos);
    }

    /**
     * FinRonda (hilo del Timer) la llama cuando se acaba el tiempo de la pregunta n.
     * Pre: ninguna (la tarea puede llegar tarde, cuando la ronda ya terminó).
     * Post: los que no habían respondido reciben TIEMPO y se descuenta por ellos,
     *       para que la partida continúe.
     */
    public synchronized void cerrarPorTiempo(int n) {
        if (n != preguntaActual) {
            return;   // esa ronda ya terminó: la tarea ha llegado tarde
        }

        mostrarConId("Fin del tiempo para la pregunta " + n);

        for (Jugador j : jugadores) {
            if (!hanRespondido.contains(j)) {
                hanRespondido.add(j);
                j.enviar(Protocolo.construir(Protocolo.RESULTADO, "TIEMPO"));
                respuestasRonda.countDown();
            }
        }
    }

    /** Devuelve el número de la partida. */
    public int getId() { return id; }

    /** Escribe en la consola del servidor indicando de qué partida es el mensaje. */
    private void mostrarConId(String mensaje) {
        System.out.println("[Partida " + id + "] " + mensaje);
    }


}