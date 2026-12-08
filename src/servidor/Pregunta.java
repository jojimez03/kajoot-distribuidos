package servidor;

import comun.Protocolo;

/**
 * Pregunta tipo test: un enunciado con 4 opciones (A, B, C, D) y la respuesta correcta.
 * La correcta nunca sale del servidor: no va en el mensaje PREGUNTA,
 * así los clientes no pueden hacer trampa.
 */
public class Pregunta {
    
    private String enunciado;
    private String[] opciones;  // en orden: [0]=A, [1]=B, [2]=C, [3]=D
    private String correcta;    // "A", "B", "C" o "D"

    /**
     * Crea una pregunta.
     * Pre: opciones tiene exactamente 4 elementos y correcta es A, B, C o D.
     * Post: la pregunta queda lista para enviarse y corregirse.
     */
    public Pregunta(String enunciado, String[] opciones, String correcta){
        this.enunciado=enunciado;
        this.opciones=opciones;
        this.correcta=correcta;
    }

    /**
     * Comprueba si la letra que ha mandado el jugador es la correcta.
     * Pre: ninguna.
     * Post: devuelve true si es correcta y false en caso contrario
     *       (da igual mayúscula o minúscula).
     */
    public boolean esCorrecta(String respuesta){
        return this.correcta.equalsIgnoreCase(respuesta);
    }

    /**
     * Construye el mensaje PREGUNTA|n|total|enunciado|A|B|C|D para enviar a los jugadores.
     * Pre: n está entre 1 y total.
     * Post: devuelve el mensaje sin la respuesta correcta.
     */
    public String toMensaje (int n, int total){
        // n y total vienen de fuera: la pregunta no sabe en qué posición de la partida va
        return Protocolo.construir(Protocolo.PREGUNTA, String.valueOf(n), String.valueOf(total), 
            this.enunciado, this.opciones[0],this.opciones[1],this.opciones[2],this.opciones[3]);
    }


}
