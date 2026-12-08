# kajoot-distribuidos

Juego de preguntas multijugador en red local, inspirado en Kahoot, desarrollado en Java
para la asignatura **Sistemas Distribuidos** (Grado en Ingeniería Informática, Universidad de La Rioja).

Un servidor dirige las partidas y varios clientes se conectan por TCP para responder
las mismas preguntas a la vez, con tiempo límite y ranking en directo.
El servidor puede jugar partidas seguidas y varias a la vez, y los jugadores pueden usar
un cliente de consola o un cliente con ventana (pueden mezclarse en la misma partida).

## Estructura

```
datos/
├── preguntas.xml             Banco de preguntas de la partida
└── preguntas.dtd             Estructura que debe cumplir el XML de preguntas
src/
├── comun/
│   └── Protocolo.java        Formato de los mensajes (compartido por cliente y servidor)
├── servidor/
│   ├── ServidorKajoot.java   Punto de entrada: acepta conexiones y crea la partida
│   ├── AtenderJugador.java   Hilo por jugador: saludo y lectura de respuestas
│   ├── Jugador.java          Envoltorio del socket de cada jugador (nombre, puntos)
│   ├── Partida.java          Lógica del juego: rondas, respuestas y ranking
│   ├── FinRonda.java         Tarea programada que cierra la ronda al acabar el tiempo
│   ├── Pregunta.java         Una pregunta con 4 opciones
│   └── BancoPreguntas.java   Carga las preguntas desde el XML (DOM)
└── cliente/
    ├── ClienteKajoot.java    Punto de entrada: lee el teclado y envía respuestas
    ├── EscucharServidor.java  Hilo que muestra todo lo que envía el servidor
    └── ClienteVentana.java    Cliente con ventana (Swing): botones de colores, cuenta atrás y ranking
```

## Cómo funciona una partida

1. **Arranque.** El host inicia el servidor, que carga las preguntas del XML y abre
   la primera partida. La partida queda esperando en su propio hilo.
2. **Conexión.** Cada jugador abre un cliente (de consola o de ventana) y escribe su nombre.
   El servidor le asigna un hilo propio y lo mete en la partida abierta.
3. **Inicio.** Cuando el host escribe `start` en la consola del servidor, la partida empieza
   con los jugadores que haya, y se abre otra nueva para los que lleguen después.
4. **Rondas.** Para cada pregunta:
   - el servidor la envía **a todos a la vez**;
   - cada jugador responde con una letra (A-D) y recibe al momento si ha acertado o fallado
     (10 puntos por acierto);
   - la ronda termina cuando han respondido todos **o** se agotan los 20 segundos
     (a quien no ha contestado se le notifica "tiempo agotado");
   - el servidor envía a todos el **ranking actualizado** y deja unos segundos para verlo.
5. **Fin.** Tras la última pregunta, todos reciben el ranking final.
   El servidor sigue funcionando: mientras tanto, la siguiente partida ya se puede estar llenando o jugando.

En la consola del servidor, cada mensaje indica de qué partida es:

```
[Partida 1] Abierta: esperando jugadores
[Partida 1] Se ha unido Ana
[Partida 1] Se ha unido Jon
[Partida 1] Empieza la partida con 2 jugadores
[Partida 2] Abierta: esperando jugadores
[Partida 1] Fin del tiempo para la pregunta 1
[Partida 1] Partida terminada: Ana:30|Jon:20
```

## Preguntas

Las preguntas se cargan al arrancar el servidor desde `datos/preguntas.xml`, que debe
cumplir `datos/preguntas.dtd`: al menos una pregunta, cada una con un enunciado,
exactamente 4 opciones (en orden A, B, C, D) y el atributo `correcta`.

```xml
<pregunta correcta="B">
    <enunciado>¿Cuál es la capital de Francia?</enunciado>
    <opcion>Madrid</opcion>
    <opcion>París</opcion>
    <opcion>Londres</opcion>
    <opcion>Roma</opcion>
</pregunta>
```

Para cambiar o añadir preguntas basta con editar el XML.

## Protocolo

Mensajes de texto, una línea por mensaje, con los campos separados por `|`.

| Dirección | Mensaje | Significado |
|---|---|---|
| C → S | `NOMBRE\|Jon` | Unirse a la partida |
| S → C | `OK` / `ERROR\|motivo` | Aceptado o rechazado |
| S → C | `PREGUNTA\|n\|total\|enunciado\|A\|B\|C\|D` | Nueva pregunta |
| C → S | `RESPUESTA\|n\|letra` | Respuesta del jugador (A-D) |
| S → C | `RESULTADO\|ACIERTO`, `FALLO` o `TIEMPO` | Corrección |
| S → C | `RANKING\|Ana:30\|Jon:20` | Clasificación tras cada pregunta |
| S → C | `FIN\|Ana:30\|Jon:20` | Ranking final |


## Cómo ejecutarlo

Requisitos: JDK 21.

### Forma rápida (doble clic)

En la raíz del proyecto (junto a la carpeta `datos/`):

1. Doble clic en **`Servidor.bat`**: se abre la consola del servidor.
2. Doble clic en **`Kajoot.jar`** una vez por cada jugador: se abre la ventana del juego.
3. Cuando estén todos, escribe `start` en la consola del servidor.

### Desde VS Code

1. Abre la carpeta del proyecto en VS Code.
2. **Servidor:** abre `src/servidor/ServidorKajoot.java` y pulsa **Run** encima del `main`.
   En la terminal aparecerá `[Partida 1] Abierta: esperando jugadores`.
3. **Jugadores:** abre `src/cliente/ClienteVentana.java` y pulsa **Run** una vez por cada jugador.
   En cada ventana, deja la IP en `localhost`, escribe un nombre y pulsa **Entrar**.
   (También se puede jugar desde la consola con `ClienteKajoot.java`).
4. **Empezar:** cuando estén todos, escribe `start` en la terminal del servidor y pulsa Enter.

### Desde la terminal

Todos los comandos se ejecutan **desde la raíz del proyecto**
(el servidor busca las preguntas en `datos/preguntas.xml`).

```bash
# 1. Compilar
javac -encoding UTF-8 -d bin src/comun/*.java src/servidor/*.java src/cliente/*.java

# 2. Arrancar el servidor
java -cp bin servidor.ServidorKajoot

# 3. En otra terminal por cada jugador
java -cp bin cliente.ClienteVentana     # con ventana
java -cp bin cliente.ClienteKajoot      # o de consola

# 4. Cuando estén todos, escribir "start" en la terminal del servidor
```