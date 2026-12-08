package servidor;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Jugador conectado visto desde el servidor. Su socket, nombre y puntos.
 * Envuelve los streams para que el resto del servidor solo haga enviar() y leer()
 */
public class Jugador {

    private Socket socket;
    private BufferedReader entrada;   // para leer líneas del cliente
    private PrintWriter salida;       // para enviar líneas al cliente
    private String nombre;
    private int puntos;

    /**
     * Prepara los streams del socket de un jugador recién conectado.
     * Pre: socket está conectado.
     * Post: el jugador puede enviar y leer, con 0 puntos y sin nombre todavía
     */
    public Jugador(Socket socket) throws IOException {
        this.socket=socket;
        this.entrada = new BufferedReader(
            new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.salida = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
        this.puntos=0;
        // el nombre no lo se al crear el Jugador
    }

    /**
     * Envía una línea al cliente.
     * Pre: mensaje está construido con Protocolo.construir.
     * Post: el mensaje se ha enviado (si el cliente ya no está, sin error).
     */
    public void enviar(String mensaje) {
        // La pueden llamar dos hilos a la vez (Partida y AtenderJugador), pero
        // println de PrintWriter ya es synchronized por dentro: las líneas no se mezclan
        salida.println(mensaje);
    }

    /**
     * Lee la siguiente línea del cliente. Se bloquea hasta que llegue algo.
     * Pre: ninguna.
     * Post: devuelve la línea, o null si el cliente se ha desconectado.
     */
    public String leer() throws IOException {
        return entrada.readLine();
    }

    /** Suma p puntos al jugador. */
    public void sumarPuntos(int p) { this.puntos+=p;}

    /** Devuelve el nombre del jugador (null hasta que se recibe NOMBRE). */
    public String getNombre() { return this.nombre; }

    /** Pone el nombre que ha mandado el cliente en el mensaje NOMBRE. */
    public void setNombre(String nombre) { this.nombre=nombre; }

    /** Devuelve los puntos del jugador. */
    public int getPuntos() { return this.puntos; }
    
    /**
     * Cierra la conexión con el cliente.
     * Pre: ninguna (se puede llamar aunque ya esté cerrada).
     * Post: el socket está cerrado; si el cliente estaba en leer(), recibirá null o una excepción.
     */
    public void cerrar() {
        try{
            socket.close();
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}