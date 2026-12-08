package servidor;

import java.util.*;
import java.util.concurrent.CountDownLatch;

import comun.Protocolo;

/** 
 * Flujo de una Partida. Corre en su propio hilo: espera a que estén todos, manda cada pregunda a todos, 
 * espera respuestas (o que s acabe el tiempo limite) y manda el ranking.
 * Los hilos AtenderJugador y el Timer llaman a sus métodos desde fuera, por eso los que tocan el estado
 * de la ronda son syncronized.
 */
public class Partida implements Runnable{

    private static final int SEGUNDOS = 20;

    private List<Pregunta> preguntas;
    private List<Jugador> jugadores;

    // cuantos jugadores se esperan.
    private int numJugadores;

    private CountDownLatch arranque;   // llega a 0 cuando el host escribe "start"
    private boolean empezada;          // true en cuanto el host la arranca
    private CountDownLatch respuestasRonda; // llega a 0 cuando han respondido todos

    // numero de la pregunta actual
    private int preguntaActual;

    // llevar el control de los jugadores que si han respondido
    private Set<Jugador> hanRespondido;

    private Timer timer;

    private int id; // numero partida, para mensajes del servidor

    public Partida(List<Pregunta> preguntas, int id){
        this.preguntas=preguntas;
        this.arranque=new CountDownLatch(1);
        this.empezada=false;

        this.jugadores = new ArrayList<>();

        this.hanRespondido= new HashSet<>();
        this.timer = new Timer();
        this.id=id;
    }

    // Mete a un Jugador en la partida. Devuelve false si ya está llena.
    public boolean unirse(Jugador j){
        if (empezada) {
            return false;
        }
        jugadores.add(j);
        return true;
    }

    // La arranca el host: los que estén dentro juegan, ya no entra nadie más
    public synchronized void empezar() {
        empezada = true;
        arranque.countDown();
    }

    // Cuántos jugadores hay dentro (para no arrancar una partida vacía)
    public synchronized int getNumJugadores() {
        return jugadores.size();
    }

    // El bucle del juego
    public void run(){
        try{
            // espero a que el host diga start.
            arranque.await();
            mostrarConId("Empieza la partida con " + jugadores.size() + " jugadores");

            int numPreguntas=preguntas.size();
            this.preguntaActual=1;

            for(Pregunta p: preguntas){
                // preparar la ronda antes de enviar la pregunta
                respuestasRonda = new CountDownLatch(jugadores.size());
                hanRespondido.clear();  // pregunta nueva --> todavia nadie ha respondido
                
                String mensajePreg = p.toMensaje(preguntaActual, numPreguntas);
                enviarATodos(mensajePreg);

                FinRonda tarea = new FinRonda(this, preguntaActual);
                timer.schedule(tarea, SEGUNDOS * 1000);  

                respuestasRonda.await();
                tarea.cancel();

                enviarATodos(Protocolo.construir(Protocolo.RANKING, ranking()));


                preguntaActual++;
            }

            String rankingFinal = ranking();
            enviarATodos(Protocolo.construir(Protocolo.FIN, rankingFinal));
            mostrarConId("Partida terminada: " + rankingFinal);
            timer.cancel();

        }catch (InterruptedException e){
            e.printStackTrace();
        }
    }

    // manda el mismo mensaje a todos los jugadores
    public void enviarATodos(String mensaje){
        for(Jugador j:jugadores){
            j.enviar(mensaje);
        }
    }

    // AtenderJugador la llama para regstrar la respuesta de un jugador.
    // Aqui se corrige, suma puntos y avisa de que ha respondido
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

    // devuelve el ranking, de mas a menos puntos
    private String ranking(){
        List<Jugador> quedan = new ArrayList<>(jugadores); // copia
        String[] campos = new String[quedan.size()];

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

    // FinRonda (hilo del Timer) la llama cuando se acaba el tiempo:
    // avisa a los que no han respondido y descuenta por ellos para que la partida continue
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

    public int getId() { return id; }

    // Escribe en la consola del servidor indicando de qué partida es
    private void mostrarConId(String mensaje) {
        System.out.println("[Partida " + id + "] " + mensaje);
    }


}