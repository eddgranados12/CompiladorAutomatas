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
    private static final String RUTA_TABLA = System.getProperty("user.home") + File.separator + "Tabla de simbolos.dat";

    // Colores de resaltado (definidos por el equipo)
    private static final String COLOR_RESERVADA  = "#569CD6";
    private static final String COLOR_ENTERO     = "#B5CEA8";
    private static final String COLOR_DECIMAL    = "#B5CEA8";
    private static final String COLOR_CADENA     = "#CE9178";
    private static final String COLOR_CARACTER   = "#CE9178";
    private static final String COLOR_COMENTARIO = "#6A9955";
    private static final String COLOR_OPERADOR   = "#D4D4D4";
    private static final String COLOR_ERROR      = "#F44747";
    private static final String COLOR_IDENTIFICADOR = "#9CDCFE";
    private static final String COLOR_DEFAULT    = "#D4D4D4";

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        configurarTabla();
        inicializarTablaSimbolos();
        configurarEditorListener();
        setStatus("Listo — NovLang IDE");
    }

    // Configuración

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

    private void configurarEditorListener() {
        // Resaltar sintaxis conforme se escribe
        editorCodigo.textProperty().addListener((obs, viejo, nuevo) -> {
            resaltarSintaxis(nuevo);
        });
    }

    // Acciones del menú / botones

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
                new FileChooser.ExtensionFilter("Archivos NovLang", "*.nov")
        );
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

        // Paso 1: Cargar palabras reservadas de forma secuencial
        cargarPalabrasReservadas();

        // Paso 2: Tokenizar
        AnalizadorLexico lexer = new AnalizadorLexico(codigo);
        lexer.analizar();

        List<Token>  tokens  = lexer.getTokens();
        List<String> errores = lexer.getErrores();

        // Paso 3: Agregar tokens via AFD a la tabla
        int tokensValidos = 0;
        for (Token t : tokens) {
            if (t.getTipo() == TipoToken.EOF) continue;

            if (t.getTipo() == TipoToken.IDENTIFICADOR ||
                    t.getTipo() == TipoToken.ENTERO        ||
                    t.getTipo() == TipoToken.DECIMAL) {
                try {
                    tablaSimbolos.agregarSecuencial(t.getLexema(), t.getTipo(), t.getLinea(), t.getColumna());
                    tokensValidos++;
                } catch (IOException e) {
                    appendError("Error al escribir en tabla: " + e.getMessage());
                }
            }
            if (t.getTipo() != TipoToken.ERROR) tokensValidos++;
        }

        // Paso 4: Reportar errores
        if (errores.isEmpty()) {
            areaErrores.setText("✓ Análisis léxico completado sin errores.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String err : errores) sb.append(err).append("\n");
            areaErrores.setText(sb.toString());
        }

        // Paso 5: Actualizar tabla visual
        for (TablaSimbolos.EntradaTabla e : tablaSimbolos.getEntradas()) {
            tablaSimbolosView.getItems().add(new FilaTabla(
                    e.getLexema(), e.getTipo().name(), e.getLinea(), e.getColumna()
            ));
        }

        int numTokens  = (int) tokens.stream().filter(t -> t.getTipo() != TipoToken.EOF).count();
        int numErrores = errores.size();
        contadorTokens.setText("Tokens: " + numTokens);
        contadorErrores.setText("Errores: " + numErrores);
        setStatus(numErrores == 0
                ? "✓ Compilado correctamente — " + numTokens + " tokens"
                : "⚠ Compilado con " + numErrores + " error(es)");

        // Resaltar de nuevo tras compilar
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
                        "Ruta: " + RUTA_TABLA
        );
        alert.showAndWait();
    }

    // Lógica de compilación

    private void cargarPalabrasReservadas() {
        String[] reservadas = AnalizadorLexico.getPalabrasReservadas();
        for (String pr : reservadas) {
            try {
                tablaSimbolos.agregarSecuencial(pr, TipoToken.RESERVADA, 0, 0);
            } catch (IOException e) {
                appendError("Error al cargar palabra reservada '" + pr + "': " + e.getMessage());
            }
        }
    }

    // Resaltado de sintaxis

    private void resaltarSintaxis(String texto) {
        if (editorResaltado == null) return;
        editorResaltado.getChildren().clear();
        if (texto == null || texto.isEmpty()) return;

        AnalizadorLexico lexer = new AnalizadorLexico(texto);
        lexer.analizar();

        // Reconstruimos el texto posicionalmente
        List<Token> tokens = lexer.getTokens();
        int cursor = 0;

        for (Token tok : tokens) {
            if (tok.getTipo() == TipoToken.EOF) break;

            // Texto antes del token (espacios, saltos)
            // Buscamos el lexema en el texto original desde cursor
            int idx = texto.indexOf(tok.getLexema(), cursor);
            if (idx < 0) continue;

            if (idx > cursor) {
                Text espacios = new Text(texto.substring(cursor, idx));
                espacios.setStyle("-fx-fill: " + COLOR_DEFAULT + ";");
                editorResaltado.getChildren().add(espacios);
            }

            Text tokenText = new Text(tok.getLexema());
            String color = obtenerColor(tok.getTipo());
            tokenText.setStyle("-fx-fill: " + color + "; -fx-font-family: 'JetBrains Mono', 'Courier New', monospace; -fx-font-size: 14px;");
            editorResaltado.getChildren().add(tokenText);
            cursor = idx + tok.getLexema().length();
        }

        // Resto del texto
        if (cursor < texto.length()) {
            Text resto = new Text(texto.substring(cursor));
            resto.setStyle("-fx-fill: " + COLOR_DEFAULT + ";");
            editorResaltado.getChildren().add(resto);
        }
    }

    private String obtenerColor(TipoToken tipo) {
        switch (tipo) {
            case RESERVADA:           return COLOR_RESERVADA;
            case IDENTIFICADOR:       return COLOR_IDENTIFICADOR;
            case ENTERO:              return COLOR_ENTERO;
            case DECIMAL:             return COLOR_DECIMAL;
            case CADENA:              return COLOR_CADENA;
            case CARACTER:            return COLOR_CARACTER;
            case OPERADOR_ARITMETICO:
            case OPERADOR_RELACIONAL:
            case OPERADOR_LOGICO:
            case ASIGNACION:          return COLOR_OPERADOR;
            case ERROR:               return COLOR_ERROR;
            default:                  return COLOR_DEFAULT;
        }
    }

    // Helpers

    private void setStatus(String msg) {
        if (statusBar != null) statusBar.setText(msg);
    }

    private void mostrarError(String msg) {
        appendError(msg);
    }

    private void appendError(String msg) {
        if (areaErrores != null) {
            areaErrores.appendText(msg + "\n");
        }
    }

    // Clase FilaTabla (bean para TableView)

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
