package servidor;

import java.util.TimerTask;

/**
 * Tarea programada para cerrar una ronda cuando se acaba el tiempo.
 * Partida la programa al enviar cada pregunta y cancela si todos responden antes.
 */
public class FinRonda extends TimerTask {

    private Partida partida;
    private int n;   // número de la pregunta que debe cerrar

    /**
     * Crea la tarea que cerrará la pregunta n de una partida.
     * Pre: n es la pregunta que se acaba de enviar.
     * Post: la tarea está lista para programarse con timer.schedule.
     */
    public FinRonda(Partida partida, int n) {
        this.partida = partida;
        this.n = n;
    }

    /**
     * Avisa a la partida de que se ha acabado el tiempo de la pregunta n.
     * Pre: han pasado los segundos programados y la tarea no se ha cancelado.
     * Post: la partida ha cerrado la ronda (o nada, si ya había terminado).
     */
    @Override
    public void run() {
        partida.cerrarPorTiempo(n);
    }
}