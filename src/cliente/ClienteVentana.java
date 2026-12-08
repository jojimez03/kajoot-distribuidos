package cliente;

import java.awt.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import comun.Protocolo;

/**
 * Cliente del Kajoot con ventana (Swing). Usa el mismo protocolo que ClienteKajoot,
 * así que en una misma partida pueden jugar clientes de consola y de ventana.
 *
 * Igual que el cliente de consola, usa dos hilos:
 *  - el hilo "red" se conecta, hace el saludo y después escucha al servidor
 *    (lo mismo que EscucharServidor);
 *  - el hilo de Swing (EDT) dibuja la ventana y reacciona a los botones,
 *    que envían RESPUESTA|n|letra (lo mismo que el bucle del teclado).
 * Regla de Swing: la ventana solo se toca desde el EDT, por eso el hilo "red"
 * pide los cambios con SwingUtilities.invokeLater.
 */
@SuppressWarnings("serial")   // la ventana nunca se serializa; quita el aviso de VS Code
public class ClienteVentana extends JFrame {

    // Tiene que coincidir con Partida.SEGUNDOS (solo se usa para la cuenta atrás visual)
    private static final int SEGUNDOS = 20;

    // Colores
    private static final Color FONDO       = new Color(0x2B2D42);
    private static final Color TEXTO       = Color.WHITE;
    private static final Color TEXTO_SUAVE = new Color(0xC9CBD9);
    private static final Color[] COLOR_OPCION = {
        new Color(0xE63946),   // A
        new Color(0x1D6FD6),   // B
        new Color(0xE9A100),   // C
        new Color(0x2A9D4B)    // D
    };
    private static final Color VERDE  = new Color(0x2A9D4B);
    private static final Color ROJO   = new Color(0xC0392B);
    private static final Color GRIS   = new Color(0x5C5F73);
    private static final Color APAGADO = new Color(0x44475A);
    private static final String[] LETRAS = {"A", "B", "C", "D"};

    // Pantallas (CardLayout: solo se ve una a la vez)
    private final CardLayout cartas = new CardLayout();
    private final JPanel contenedor = new JPanel(cartas);

    // Pantalla de inicio
    private final JTextField campoIp = new JTextField("localhost", 15);
    private final JTextField campoNombre = new JTextField(15);
    private final JButton botonEntrar = new JButton("Entrar");
    private final JLabel avisoInicio = new JLabel(" ");

    // Pantalla de pregunta
    private final JLabel etiquetaNumero = new JLabel();
    private final JLabel etiquetaTiempo = new JLabel();
    private final JLabel etiquetaEnunciado = new JLabel();
    private final JLabel etiquetaEstado = new JLabel(" ");
    private final JButton[] botones = new JButton[4];
    private Timer cuentaAtras;
    private int segundosRestantes;

    // Pantalla de mensajes (espera, resultado, ranking y fin)
    private final JPanel panelMensaje = new JPanel(new BorderLayout());
    private final JLabel etiquetaTitulo = new JLabel("", SwingConstants.CENTER);
    private final JLabel etiquetaCuerpo = new JLabel("", SwingConstants.CENTER);
    private final JButton botonSalir = new JButton("Salir");

    // Red
    private PrintWriter salida;
    private String nombre;
    private int preguntaActual = 0;   // solo lo usa el EDT (se cambia vía invokeLater)

    // Último resultado: se repite en la pantalla del ranking, porque si eres el último
    // en responder, el RANKING llega justo después del RESULTADO y no daría tiempo a verlo
    private Color colorResultado = FONDO;
    private String textoResultado = "Ranking";

    public ClienteVentana() {
        super("Kajoot");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(760, 540));

        contenedor.add(crearPantallaInicio(), "inicio");
        contenedor.add(crearPantallaPregunta(), "pregunta");
        contenedor.add(crearPantallaMensaje(), "mensaje");
        setContentPane(contenedor);

        pack();
        setSize(860, 600);
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------
    // Construcción de las pantallas
    // ------------------------------------------------------------------

    private JPanel crearPantallaInicio() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(FONDO);

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel titulo = etiqueta("Kajoot", 64, true, TEXTO);
        titulo.setHorizontalAlignment(SwingConstants.CENTER);
        c.gridy = 0; c.insets = new Insets(8, 8, 2, 8);
        p.add(titulo, c);

        JLabel subtitulo = etiqueta("Juego de preguntas en red", 18, false, TEXTO_SUAVE);
        subtitulo.setHorizontalAlignment(SwingConstants.CENTER);
        c.gridy = 1; c.insets = new Insets(0, 8, 28, 8);
        p.add(subtitulo, c);

        c.insets = new Insets(6, 8, 2, 8);
        c.gridy = 2; p.add(etiqueta("IP del servidor", 15, false, TEXTO_SUAVE), c);
        c.gridy = 3; p.add(estilizarCampo(campoIp), c);
        c.gridy = 4; p.add(etiqueta("Tu nombre", 15, false, TEXTO_SUAVE), c);
        c.gridy = 5; p.add(estilizarCampo(campoNombre), c);

        botonEntrar.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        pintarBoton(botonEntrar, VERDE);
        botonEntrar.setPreferredSize(new Dimension(260, 52));
        c.gridy = 6; c.insets = new Insets(22, 8, 8, 8);
        p.add(botonEntrar, c);

        avisoInicio.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        avisoInicio.setForeground(new Color(0xFF8A8A));
        avisoInicio.setHorizontalAlignment(SwingConstants.CENTER);
        c.gridy = 7; c.insets = new Insets(4, 8, 8, 8);
        p.add(avisoInicio, c);

        botonEntrar.addActionListener(e -> entrar());
        campoNombre.addActionListener(e -> entrar());   // Enter en el nombre = pulsar Entrar
        return p;
    }

    private JPanel crearPantallaPregunta() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(FONDO);
        p.setBorder(new EmptyBorder(18, 22, 22, 22));

        // Arriba: número de pregunta y cuenta atrás
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        estilizar(etiquetaNumero, 18, true, TEXTO_SUAVE);
        estilizar(etiquetaTiempo, 26, true, TEXTO);
        arriba.add(etiquetaNumero, BorderLayout.WEST);
        arriba.add(etiquetaTiempo, BorderLayout.EAST);

        // Centro: enunciado
        estilizar(etiquetaEnunciado, 28, true, TEXTO);
        etiquetaEnunciado.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.add(etiquetaEnunciado, BorderLayout.CENTER);
        estilizar(etiquetaEstado, 16, false, TEXTO_SUAVE);
        etiquetaEstado.setHorizontalAlignment(SwingConstants.CENTER);
        centro.add(etiquetaEstado, BorderLayout.SOUTH);

        // Abajo: los 4 botones en una rejilla 2x2
        JPanel rejilla = new JPanel(new GridLayout(2, 2, 14, 14));
        rejilla.setOpaque(false);
        rejilla.setPreferredSize(new Dimension(700, 250));
        for (int i = 0; i < 4; i++) {
            JButton b = new JButton();
            b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setBorder(new EmptyBorder(10, 18, 10, 18));
            pintarBoton(b, COLOR_OPCION[i]);
            final int indice = i;
            b.addActionListener(e -> responder(indice));
            botones[i] = b;
            rejilla.add(b);
        }

        p.add(arriba, BorderLayout.NORTH);
        p.add(centro, BorderLayout.CENTER);
        p.add(rejilla, BorderLayout.SOUTH);

        // Cuenta atrás visual (javax.swing.Timer: se ejecuta en el EDT)
        cuentaAtras = new Timer(1000, e -> {
            segundosRestantes--;
            if (segundosRestantes <= 0) {
                segundosRestantes = 0;
                cuentaAtras.stop();
            }
            actualizarTiempo();
        });
        return p;
    }

    private JPanel crearPantallaMensaje() {
        panelMensaje.setBorder(new EmptyBorder(30, 30, 30, 30));
        estilizar(etiquetaTitulo, 46, true, TEXTO);
        estilizar(etiquetaCuerpo, 22, false, TEXTO);

        botonSalir.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        pintarBoton(botonSalir, GRIS);
        botonSalir.setPreferredSize(new Dimension(180, 48));
        botonSalir.addActionListener(e -> System.exit(0));
        botonSalir.setVisible(false);
        JPanel abajo = new JPanel();
        abajo.setOpaque(false);
        abajo.add(botonSalir);

        panelMensaje.add(etiquetaTitulo, BorderLayout.NORTH);
        panelMensaje.add(etiquetaCuerpo, BorderLayout.CENTER);
        panelMensaje.add(abajo, BorderLayout.SOUTH);
        return panelMensaje;
    }

    // ------------------------------------------------------------------
    // Acciones del usuario (se ejecutan en el EDT)
    // ------------------------------------------------------------------

    /** Botón Entrar: valida los campos y lanza el hilo de red. */
    private void entrar() {
        String ip = campoIp.getText().trim();
        String nom = campoNombre.getText().trim();
        if (ip.isEmpty() || nom.isEmpty()) {
            avisoInicio.setText("Escribe la IP del servidor y tu nombre");
            return;
        }
        if (nom.contains("|")) {
            avisoInicio.setText("El nombre no puede contener el carácter |");
            return;
        }
        nombre = nom;
        botonEntrar.setEnabled(false);
        avisoInicio.setText("Conectando...");

        // La red va en otro hilo: si se hiciera aquí, la ventana se congelaría
        new Thread(() -> conectarYEscuchar(ip, nom)).start();
    }

    /** Botón de respuesta: envía RESPUESTA|n|letra y bloquea los botones. */
    private void responder(int indice) {
        String letra = LETRAS[indice];
        salida.println(Protocolo.construir(Protocolo.RESPUESTA, String.valueOf(preguntaActual), letra));

        // Se deja en color solo la elegida; el resto se apagan
        for (int i = 0; i < 4; i++) {
            botones[i].setEnabled(false);
            if (i != indice) {
                pintarBoton(botones[i], APAGADO);
            }
        }
        etiquetaEstado.setText("Respuesta enviada. Esperando al resto de jugadores...");
    }

    // ------------------------------------------------------------------
    // Hilo de red: saludo y escucha del servidor
    // ------------------------------------------------------------------

    /** Se ejecuta en el hilo "red". Equivale a ClienteKajoot (saludo) + EscucharServidor. */
    private void conectarYEscuchar(String ip, String nom) {
        try {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(ip, Protocolo.PUERTO), 4000);
            BufferedReader entrada = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            salida = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);

            // Saludo
            salida.println(Protocolo.construir(Protocolo.NOMBRE, nom));
            String respuesta = entrada.readLine();
            if (respuesta == null || !respuesta.equals(Protocolo.OK)) {
                String motivo = (respuesta == null) ? "el servidor ha cerrado la conexión" : respuesta;
                SwingUtilities.invokeLater(() -> errorInicio("No se pudo entrar: " + motivo));
                socket.close();
                return;
            }
            SwingUtilities.invokeLater(() -> mostrarMensaje(FONDO, "¡Dentro, " + nom + "!",
                    "Esperando a que el host empiece la partida...", false));

            // Escuchar al servidor hasta FIN o hasta que se corte la conexión
            String linea;
            while ((linea = entrada.readLine()) != null) {
                final String[] campos = Protocolo.partir(linea);
                SwingUtilities.invokeLater(() -> procesar(campos));
                if (campos[0].equals(Protocolo.FIN)) {
                    socket.close();
                    return;
                }
            }
            SwingUtilities.invokeLater(() -> mostrarMensaje(GRIS, "Desconectado",
                    "El servidor ha cerrado la conexión", true));

        } catch (IOException e) {
            if (salida == null) {
                SwingUtilities.invokeLater(() -> errorInicio("No se pudo conectar con " + ip));
            } else {
                SwingUtilities.invokeLater(() -> mostrarMensaje(GRIS, "Conexión perdida",
                        "Se ha perdido la conexión con el servidor", true));
            }
        }
    }

    /** Reacciona a un mensaje del servidor. Se ejecuta en el EDT. */
    private void procesar(String[] c) {
        switch (c[0]) {
            case Protocolo.PREGUNTA:
                // PREGUNTA|n|total|enunciado|A|B|C|D
                mostrarPregunta(Integer.parseInt(c[1]), c[2], c[3], new String[] {c[4], c[5], c[6], c[7]});
                break;

            case Protocolo.RESULTADO:
                cuentaAtras.stop();
                if (c[1].equals("ACIERTO")) {
                    colorResultado = VERDE;
                    textoResultado = "¡Correcto! +10";
                } else if (c[1].equals("FALLO")) {
                    colorResultado = ROJO;
                    textoResultado = "Incorrecto";
                } else {
                    colorResultado = GRIS;
                    textoResultado = "¡Se acabó el tiempo!";
                }
                mostrarMensaje(colorResultado, textoResultado, "Esperando al resto de jugadores...", false);
                break;

            case Protocolo.RANKING:
                mostrarMensaje(colorResultado, textoResultado, textoRanking(c, 5), false);
                break;

            case Protocolo.ERROR:
                JOptionPane.showMessageDialog(this, c.length > 1 ? c[1] : "Error", "Error",
                        JOptionPane.ERROR_MESSAGE);
                break;

            case Protocolo.FIN:
                cuentaAtras.stop();
                mostrarMensaje(FONDO, "Fin de la partida", textoRanking(c, 10), true);
                break;

            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // Pantallas (siempre desde el EDT)
    // ------------------------------------------------------------------

    private void mostrarPregunta(int n, String total, String enunciado, String[] opciones) {
        preguntaActual = n;
        colorResultado = FONDO;
        textoResultado = "Ranking";
        etiquetaNumero.setText("Pregunta " + n + " de " + total);
        etiquetaEnunciado.setText(html(enunciado, true));
        etiquetaEstado.setText(" ");
        for (int i = 0; i < 4; i++) {
            botones[i].setText(html(LETRAS[i] + "   " + opciones[i], false));
            pintarBoton(botones[i], COLOR_OPCION[i]);
            botones[i].setEnabled(true);
        }
        segundosRestantes = SEGUNDOS;
        actualizarTiempo();
        cuentaAtras.restart();
        cartas.show(contenedor, "pregunta");
    }

    private void actualizarTiempo() {
        etiquetaTiempo.setText(segundosRestantes + " s");
        etiquetaTiempo.setForeground(segundosRestantes <= 5 ? new Color(0xFF6B6B) : TEXTO);
    }

    private void mostrarMensaje(Color fondo, String titulo, String cuerpo, boolean conSalir) {
        panelMensaje.setBackground(fondo);
        etiquetaTitulo.setText(titulo);
        etiquetaCuerpo.setText(cuerpo.startsWith("<html>") ? cuerpo : html(cuerpo, true));
        botonSalir.setVisible(conSalir);
        cartas.show(contenedor, "mensaje");
    }

    private void errorInicio(String texto) {
        avisoInicio.setText(texto);
        botonEntrar.setEnabled(true);
        cartas.show(contenedor, "inicio");
    }

    /** Convierte "RANKING|Ana:30|Jon:20" en una lista con posiciones; resalta al propio jugador. */
    private String textoRanking(String[] c, int maximo) {
        StringBuilder sb = new StringBuilder("<html><div style='text-align:center'>");
        for (int i = 1; i < c.length && i <= maximo; i++) {
            int dosPuntos = c[i].lastIndexOf(':');
            String nom = dosPuntos >= 0 ? c[i].substring(0, dosPuntos) : c[i];
            String pts = dosPuntos >= 0 ? c[i].substring(dosPuntos + 1) : "";
            boolean soyYo = nom.equals(nombre);
            int tam = (i == 1) ? 30 : 22;
            sb.append("<div style='font-size:").append(tam).append("pt; margin:6px;")
              .append(soyYo ? " color:#FFD166;" : "").append("'>")
              .append(i).append("º &nbsp; ").append(escapar(nom))
              .append(" &nbsp;—&nbsp; ").append(escapar(pts)).append(" pts")
              .append(soyYo ? " &nbsp;(tú)" : "")
              .append("</div>");
        }
        return sb.append("</div></html>").toString();
    }

    // ------------------------------------------------------------------
    // Utilidades de estilo
    // ------------------------------------------------------------------

    /** Botón plano de un color (sin el degradado del look and feel). */
    private static void pintarBoton(JButton b, Color color) {
        b.setBackground(color);
        b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false);   // sin el degradado del look and feel...
        b.setOpaque(true);               // ...pero con el fondo plano (en este orden)
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private static JLabel etiqueta(String texto, int tam, boolean negrita, Color color) {
        JLabel l = new JLabel(texto);
        estilizar(l, tam, negrita, color);
        return l;
    }

    private static void estilizar(JLabel l, int tam, boolean negrita, Color color) {
        l.setFont(new Font(Font.SANS_SERIF, negrita ? Font.BOLD : Font.PLAIN, tam));
        l.setForeground(color);
    }

    private static JTextField estilizarCampo(JTextField f) {
        f.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x8D8FA6)),
                new EmptyBorder(8, 10, 8, 10)));
        return f;
    }

    /** Texto en HTML para que haga saltos de línea si es largo. */
    private static String html(String texto, boolean centrado) {
        return "<html><div style='text-align:" + (centrado ? "center" : "left") + "'>"
                + escapar(texto) + "</div></html>";
    }

    /** Evita que un < o & del texto rompa el HTML de la etiqueta. */
    private static String escapar(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static void main(String[] args) {
        // Look and feel multiplataforma: respeta los colores de los botones en Windows
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // si falla, se usa el de por defecto
        }
        SwingUtilities.invokeLater(() -> new ClienteVentana().setVisible(true));
    }
}