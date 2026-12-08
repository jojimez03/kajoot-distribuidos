package servidor;

import java.util.*;
import java.io.File;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Origen de las preguntas: las lee de un fichero XML (validado con preguntas.dtd)
 * usando DOM y las devuelve como lista de objetos Pregunta.
 * Es el único sitio que sabe de dónde salen las preguntas: si cambia el origen,
 * solo se toca esta clase.
 */
public class BancoPreguntas {

    private String ruta;

    /**
     * Crea el banco indicando dónde está el XML.
     * Pre: ruta es relativa a la carpeta desde la que se ejecuta el servidor (ej: "datos/preguntas.xml").
     * Post: el banco está listo; el fichero no se lee hasta llamar a cargar().
     */
    public BancoPreguntas(String ruta){
        this.ruta=ruta;
    }
    
    /**
     * Lee el XML y crea una Pregunta por cada <pregunta>.
     * Pre: el XML sigue la estructura de preguntas.dtd (enunciado, 4 opciones y atributo correcta).
     * Post: devuelve las preguntas en el mismo orden que en el XML.
     *       Si falla (no existe el fichero, XML mal escrito...) lanza la excepción
     *       para que el servidor decida qué hacer (no arrancar).
     */
    public List<Pregunta> cargar() throws Exception{

        List<Pregunta> preguntas = new ArrayList<>();

        // parsear y obtener el árbol DOM
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new File(ruta));

        // elementos <pregunta>
        NodeList nodos = doc.getElementsByTagName("pregunta");

        // recorrer nodos y crear obetos pregunta
        for (int i = 0; i < nodos.getLength(); i++) {
            Element e = (Element) nodos.item(i);
            String correcta = e.getAttribute("correcta");

            // getElementsByTagName sobre "e" busca solo dentro de ESTA pregunta
            String enunciado = e.getElementsByTagName("enunciado").item(0).getTextContent();

            NodeList ops = e.getElementsByTagName("opcion");
            String[] opciones = new String[4];
            for (int j = 0; j < 4; j++) {
                opciones[j] = ops.item(j).getTextContent();
            }

            preguntas.add(new Pregunta(enunciado, opciones, correcta));
        }
        
        return preguntas;
    }

}
