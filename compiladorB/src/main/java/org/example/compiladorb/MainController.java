package org.example.compiladorb;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.text.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.*;
import java.net.URL;
import java.nio.file.*;
import java.util.*;

public class MainController implements Initializable {

    // FXML Referencias
    @FXML private TextArea editorCodigo;
    @FXML private TextArea areaErrores;
    @FXML private TableView<FilaTabla> tablaSimbolosView;
    @FXML private TableColumn<FilaTabla, String>  colLexema;
    @FXML private TableColumn<FilaTabla, String>  colTipo;
    @FXML private TableColumn<FilaTabla, Integer> colLinea;
    @FXML private TableColumn<FilaTabla, Integer> colColumna;
    @FXML private Label statusBar;
    @FXML private Label contadorTokens;
    @FXML private Label contadorErrores;
    @FXML private TextFlow editorResaltado;
    @FXML private ScrollPane scrollResaltado;
    @FXML private StackPane editorStack;

    // Estado interno
    private TablaSimbolos tablaSimbolos;
    private static final String RUTA_TABLA =
            System.getProperty("user.home") + File.separator + "Tabla de simbolos.dat";

    // Colores de resaltado
    private static final String COLOR_RESERVADA     = "#569CD6";
    private static final String COLOR_ENTERO        = "#B5CEA8";
    private static final String COLOR_DECIMAL       = "#B5CEA8";
    private static final String COLOR_CADENA        = "#CE9178";
    private static final String COLOR_CARACTER      = "#CE9178";
    private static final String COLOR_COMENTARIO    = "#6A9955";
    private static final String COLOR_OPERADOR      = "#D4D4D4";
    private static final String COLOR_ERROR         = "#F44747";
    private static final String COLOR_IDENTIFICADOR = "#9CDCFE";
    private static final String COLOR_DEFAULT       = "#D4D4D4";

    private static final String FONT_STYLE =
            "-fx-font-family: 'JetBrains Mono', 'Courier New', monospace; -fx-font-size: 14px;";

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        configurarTabla();
        inicializarTablaSimbolos();
        configurarEditorListener();
        setStatus("Listo — NovLang IDE");

        // Configurar overlay después de que el scene esté montado
        Platform.runLater(this::configurarEditorOverlay);
    }

    // ── Configuración ───────────────────────────────────────────

    private void configurarTabla() {
        colLexema.setCellValueFactory(new PropertyValueFactory<>("lexema"));
        colTipo.setCellValueFactory(new PropertyValueFactory<>("tipo"));
        colLinea.setCellValueFactory(new PropertyValueFactory<>("linea"));
        colColumna.setCellValueFactory(new PropertyValueFactory<>("columna"));
        tablaSimbolosView.setPlaceholder(new Label("Tabla vacía — compile para llenar"));
    }

    private void inicializarTablaSimbolos() {
        tablaSimbolos = new TablaSimbolos(RUTA_TABLA);
        try {
            tablaSimbolos.abrir();
            setStatus("Tabla de símbolos abierta: " + RUTA_TABLA);
        } catch (IOException e) {
            mostrarError("No se pudo abrir la tabla de símbolos: " + e.getMessage());
        }
    }

    /**
     * Configura la capa de resaltado de sintaxis.
     *
     * Arquitectura del StackPane del editor:
     *   ┌─ StackPane ────────────────────────────────────────────┐
     *   │  ┌─ ScrollPane (scrollResaltado) ──────────────────┐   │ ← capa inferior (fondo)
     *   │  │  └─ TextFlow (editorResaltado)  texto coloreado │   │
     *   │  └─────────────────────────────────────────────────┘   │
     *   │  ┌─ TextArea (editorCodigo) ────────────────────────┐  │ ← capa superior (input)
     *   │  │  texto TRANSPARENTE, fondo TRANSPARENTE           │  │
     *   │  └─────────────────────────────────────────────────┘   │
     *   └────────────────────────────────────────────────────────┘
     *
     * El scroll del TextArea se sincroniza con el ScrollPane del TextFlow.
     * Llamado con Platform.runLater() para que el grafo de escena esté listo.
     */
    private void configurarEditorOverlay() {
        if (editorResaltado == null || scrollResaltado == null) return;

        // 1. TextArea transparente: fondo e invisible, solo captura eventos de teclado
        editorCodigo.setStyle(
                "-fx-control-inner-background: transparent;" +
                        "-fx-background-color: transparent;" +
                        "-fx-text-fill: transparent;" +
                        "-fx-prompt-text-fill: #4B5563;" +
                        "-fx-highlight-fill: rgba(29,78,216,0.45);" +
                        "-fx-highlight-text-fill: transparent;" +
                        "-fx-font-family: 'JetBrains Mono', 'Courier New', monospace;" +
                        "-fx-font-size: 14px;" +
                        "-fx-padding: 12 12 12 12;"
        );

        // 2. ScrollPane del TextFlow: sin barras propias (las controla el TextArea)
        scrollResaltado.setStyle("-fx-background-color: #0D1117; -fx-background: #0D1117;");
        scrollResaltado.setFitToWidth(true);
        scrollResaltado.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollResaltado.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollResaltado.setPannable(false);

        // 3. TextFlow: fondo del editor
        editorResaltado.setStyle("-fx-background-color: #0D1117; -fx-padding: 12 12 12 12;");
        editorResaltado.setLineSpacing(2);

        // 4. Sincronizar scroll: buscar el ScrollPane interno del TextArea
        //    Necesita un segundo runLater porque el TextArea termina de construir
        //    su sub-grafo un frame después del primer runLater.
        Platform.runLater(() -> {
            ScrollPane interno = (ScrollPane) editorCodigo.lookup(".scroll-pane");
            if (interno != null) {
                interno.vvalueProperty().addListener((obs, o, n) ->
                        scrollResaltado.setVvalue(n.doubleValue()));
                interno.hvalueProperty().addListener((obs, o, n) ->
                        scrollResaltado.setHvalue(n.doubleValue()));
            }

            // Hacer visible el caret (cursor de escritura) blanco
            javafx.scene.Node caret = editorCodigo.lookup(".caret");
            if (caret != null) caret.setStyle("-fx-stroke: white; -fx-fill: white;");
        });
    }

    private void configurarEditorListener() {
        editorCodigo.textProperty().addListener((obs, viejo, nuevo) ->
                resaltarSintaxis(nuevo));
    }

    // ── Acciones del menú / botones ──────────────────────────────

    @FXML
    public void accionCargarArchivo() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Cargar archivo de código NovLang");
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Archivos NovLang", "*.nov", "*.novlang"),
                new FileChooser.ExtensionFilter("Archivos de texto", "*.txt"),
                new FileChooser.ExtensionFilter("Todos los archivos", "*.*")
        );
        Stage stage = (Stage) editorCodigo.getScene().getWindow();
        File archivo = fc.showOpenDialog(stage);
        if (archivo != null) {
            try {
                String contenido = new String(Files.readAllBytes(archivo.toPath()));
                editorCodigo.setText(contenido);
                setStatus("Archivo cargado: " + archivo.getName());
            } catch (IOException e) {
                mostrarError("Error al cargar archivo: " + e.getMessage());
            }
        }
    }

    @FXML
    public void accionGuardarArchivo() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Guardar código NovLang");
        fc.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Archivos NovLang", "*.nov"));
        Stage stage = (Stage) editorCodigo.getScene().getWindow();
        File archivo = fc.showSaveDialog(stage);
        if (archivo != null) {
            try {
                Files.write(archivo.toPath(), editorCodigo.getText().getBytes());
                setStatus("Archivo guardado: " + archivo.getName());
            } catch (IOException e) {
                mostrarError("Error al guardar: " + e.getMessage());
            }
        }
    }

    @FXML
    public void accionNuevo() {
        editorCodigo.clear();
        areaErrores.clear();
        tablaSimbolosView.getItems().clear();
        setStatus("Nuevo archivo");
        contadorTokens.setText("Tokens: 0");
        contadorErrores.setText("Errores: 0");
    }

    @FXML
    public void accionCompilar() {
        String codigo = editorCodigo.getText();
        if (codigo == null || codigo.trim().isEmpty()) {
            mostrarError("No hay código para compilar.");
            return;
        }

        areaErrores.clear();
        tablaSimbolosView.getItems().clear();

        try {
            tablaSimbolos.limpiar();
        } catch (IOException e) {
            appendError("Advertencia: no se pudo limpiar la tabla: " + e.getMessage());
        }

        cargarPalabrasReservadas();

        AnalizadorLexico lexer = new AnalizadorLexico(codigo);
        lexer.analizar();

        List<Token>  tokens  = lexer.getTokens();
        List<String> errores = lexer.getErrores();

        for (Token t : tokens) {
            if (t.getTipo() == TipoToken.EOF) continue;
            if (t.getTipo() == TipoToken.IDENTIFICADOR ||
                    t.getTipo() == TipoToken.ENTERO ||
                    t.getTipo() == TipoToken.DECIMAL) {
                try {
                    tablaSimbolos.agregarSecuencial(
                            t.getLexema(), t.getTipo(), t.getLinea(), t.getColumna());
                } catch (IOException e) {
                    appendError("Error al escribir en tabla: " + e.getMessage());
                }
            }
        }

        if (errores.isEmpty()) {
            areaErrores.setText("✓ Análisis léxico completado sin errores.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String err : errores) sb.append(err).append("\n");
            areaErrores.setText(sb.toString());
        }

        for (TablaSimbolos.EntradaTabla e : tablaSimbolos.getEntradas()) {
            tablaSimbolosView.getItems().add(new FilaTabla(
                    e.getLexema(), e.getTipo().name(), e.getLinea(), e.getColumna()));
        }

        int numTokens  = (int) tokens.stream().filter(t -> t.getTipo() != TipoToken.EOF).count();
        int numErrores = errores.size();
        contadorTokens.setText("Tokens: " + numTokens);
        contadorErrores.setText("Errores: " + numErrores);
        setStatus(numErrores == 0
                ? "✓ Compilado correctamente — " + numTokens + " tokens"
                : "⚠ Compilado con " + numErrores + " error(es)");

        resaltarSintaxis(codigo);
    }

    @FXML
    public void accionSalir() {
        tablaSimbolos.cerrar();
        Platform.exit();
    }

    @FXML
    public void accionAcercaDe() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Acerca de NovLang IDE");
        alert.setHeaderText("NovLang IDE — Analizador Léxico");
        alert.setContentText(
                "Lenguaje: NovLang v1.0\n" +
                        "Palabras reservadas: 20\n" +
                        "AFD Identificadores: q0→q1 (letra|_), q1→q1 (letra|dígito|_)\n" +
                        "AFD Números: q0→q1 (dígito), q1→q2 (.), q2→q3 (dígito)\n\n" +
                        "Tabla de símbolos: RandomAccessFile\n" +
                        "Ruta: " + RUTA_TABLA);
        alert.showAndWait();
    }

    // ── Lógica de compilación ────────────────────────────────────

    private void cargarPalabrasReservadas() {
        for (String pr : AnalizadorLexico.getPalabrasReservadas()) {
            try {
                tablaSimbolos.agregarSecuencial(pr, TipoToken.RESERVADA, 0, 0);
            } catch (IOException e) {
                appendError("Error al cargar palabra reservada '" + pr + "': " + e.getMessage());
            }
        }
    }

    // ── Resaltado de sintaxis ────────────────────────────────────

    private void resaltarSintaxis(String texto) {
        if (editorResaltado == null || texto == null) return;
        editorResaltado.getChildren().clear();
        if (texto.isEmpty()) return;

        int[] offsetLinea = construirMapaOffsets(texto);

        AnalizadorLexico lexer = new AnalizadorLexico(texto);
        lexer.analizar();

        int cursor = 0;

        for (Token tok : lexer.getTokens()) {
            if (tok.getTipo() == TipoToken.EOF) break;

            int lineaIdx = tok.getLinea() - 1;
            if (lineaIdx < 0 || lineaIdx >= offsetLinea.length) continue;

            int offsetAbs = offsetLinea[lineaIdx] + (tok.getColumna() - 1);
            if (offsetAbs < cursor || offsetAbs >= texto.length()) continue;

            int longitud = calcularLongitudReal(texto, tok, offsetAbs);
            if (longitud <= 0) continue;
            if (offsetAbs + longitud > texto.length())
                longitud = texto.length() - offsetAbs;

            if (offsetAbs > cursor)
                editorResaltado.getChildren().add(
                        crearTexto(texto.substring(cursor, offsetAbs), COLOR_DEFAULT));

            editorResaltado.getChildren().add(
                    crearTexto(texto.substring(offsetAbs, offsetAbs + longitud),
                            obtenerColor(tok.getTipo())));

            cursor = offsetAbs + longitud;
        }

        if (cursor < texto.length())
            editorResaltado.getChildren().add(
                    crearTexto(texto.substring(cursor), COLOR_DEFAULT));
    }

    private int[] construirMapaOffsets(String texto) {
        int numLineas = 1;
        for (int i = 0; i < texto.length(); i++)
            if (texto.charAt(i) == '\n') numLineas++;

        int[] offsets = new int[numLineas];
        offsets[0] = 0;
        int linea = 1;
        for (int i = 0; i < texto.length() && linea < numLineas; i++)
            if (texto.charAt(i) == '\n') offsets[linea++] = i + 1;

        return offsets;
    }

    private int calcularLongitudReal(String texto, Token tok, int offset) {
        if (tok.getTipo() == TipoToken.CADENA) {
            if (offset >= texto.length() || texto.charAt(offset) != '"')
                return tok.getLexema().length();
            int fin = offset + 1;
            while (fin < texto.length() && texto.charAt(fin) != '"' && texto.charAt(fin) != '\n') {
                if (texto.charAt(fin) == '\\') fin++;
                fin++;
            }
            if (fin < texto.length() && texto.charAt(fin) == '"') fin++;
            return fin - offset;
        }
        if (tok.getTipo() == TipoToken.CARACTER) {
            if (offset >= texto.length() || texto.charAt(offset) != '\'')
                return tok.getLexema().length();
            int fin = offset + 1;
            if (fin < texto.length() && texto.charAt(fin) == '\\') fin++;
            if (fin < texto.length()) fin++;
            if (fin < texto.length() && texto.charAt(fin) == '\'') fin++;
            return fin - offset;
        }
        return tok.getLexema().length();
    }

    private Text crearTexto(String contenido, String color) {
        Text t = new Text(contenido);
        t.setStyle("-fx-fill: " + color + "; " + FONT_STYLE);
        return t;
    }

    private String obtenerColor(TipoToken tipo) {
        switch (tipo) {
            case RESERVADA:            return COLOR_RESERVADA;
            case IDENTIFICADOR:        return COLOR_IDENTIFICADOR;
            case ENTERO:               return COLOR_ENTERO;
            case DECIMAL:              return COLOR_DECIMAL;
            case CADENA:               return COLOR_CADENA;
            case CARACTER:             return COLOR_CARACTER;
            case OPERADOR_ARITMETICO:
            case OPERADOR_RELACIONAL:
            case OPERADOR_LOGICO:
            case ASIGNACION:           return COLOR_OPERADOR;
            case ERROR:                return COLOR_ERROR;
            default:                   return COLOR_DEFAULT;
        }
    }

    // ── Helpers ──────────────────────────────────────────────────

    private void setStatus(String msg) {
        if (statusBar != null) statusBar.setText(msg);
    }
    private void mostrarError(String msg) { appendError(msg); }
    private void appendError(String msg) {
        if (areaErrores != null) areaErrores.appendText(msg + "\n");
    }

    // ── FilaTabla ────────────────────────────────────────────────

    public static class FilaTabla {
        private final String  lexema;
        private final String  tipo;
        private final Integer linea;
        private final Integer columna;

        public FilaTabla(String lexema, String tipo, Integer linea, Integer columna) {
            this.lexema  = lexema;
            this.tipo    = tipo;
            this.linea   = linea;
            this.columna = columna;
        }

        public String  getLexema()  { return lexema; }
        public String  getTipo()    { return tipo; }
        public Integer getLinea()   { return linea; }
        public Integer getColumna() { return columna; }
    }
}