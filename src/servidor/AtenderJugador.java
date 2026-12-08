package servidor;

import java.io.IOException;
import comun.Protocolo;

/** 
 * Hilo que se encarga de un jugador: lepide el nombre, lo mete enla partida y se queda escuchando
 * sus respuestas hasta que se va. 
 * */
public class AtenderJugador implements Runnable {

    private Jugador jugador;

    /**
     * Crea el hilo que atenderá a un jugador.
     * Pre: jugador tiene el socket ya conectado (aún sin nombre).
     * Post: el hilo está listo para lanzarse en el pool.
     */
    public AtenderJugador(Jugador jugador) {
        this.jugador=jugador;
    }

    /**
     * Saludo, unirse a la partida y escuchar respuestas, que se pasan a la partida (registrarRespuesta).
     * Pre: ninguna.
     * Post: el jugador se ha desconectado (o se le ha rechazado) y su socket está cerrado.
     */
    @Override
    public void run() {
        try {
            // lo primero quee manda el cliente es NOMBRE
            String linea1 = jugador.leer();

            if(linea1==null) return;

            String [] campos = Protocolo.partir(linea1);

            if(campos[0].equals(Protocolo.NOMBRE) && campos.length==2 && !campos[1].isEmpty()){
                jugador.setNombre(campos[1]);
                // El OK va ANTES de unir: si fuera después, la partida podría empezar
                // y mandarle la primera PREGUNTA antes que su OK
                jugador.enviar(Protocolo.OK);
            }else{
                jugador.enviar(Protocolo.construir(Protocolo.ERROR, "Error: no has introducido el nombre correctamente"));
                return;
            }

            // siempre hay una partida abierta esperando el start
            Partida partida = ServidorKajoot.unir(jugador);

            System.out.println("[Partida " + partida.getId() + "] Se ha unido " + jugador.getNombre());
        
            // A partir de aquí solo escucha los RESPUESTA|n|letra de su jugador y se los pasa
            // a la partida. Lo demás se ignora. La partida decide si la respuesta vale.
            String linea;
            while((linea=jugador.leer()) != null){ // leo las respuestas
                String[] campos2 = Protocolo.partir(linea);
                if(campos2.length == 3 && campos2[0].equals(Protocolo.RESPUESTA)){
                    try{
                        int n = Integer.parseInt(campos2[1]);
                        partida.registrarRespuesta(jugador, n, campos2[2]);
                    } catch (NumberFormatException e){
                        // numero no válido, ignoro el mensaje
                    }
                }
            }
            System.out.println("[Partida " + partida.getId() + "] " + jugador.getNombre() + " se ha desconectado");
        

        } catch (IOException e) {
            System.out.println("Error atendiendo a un jugador: " + e.getMessage());
        } finally {
            jugador.cerrar();
        }
    }
}