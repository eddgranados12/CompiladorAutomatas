package org.example.compiladorb;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
/**
 * Tabla de Símbolos implementada con RandomAccessFile.
 *
 * Formato de cada registro (fijo, 128 bytes):
 *   - lexema    : 64 chars (128 bytes UTF-16 / se guarda como bytes rellenados)
 *   - tipo      : 32 chars (64 bytes)
 *   - linea     : int (4 bytes)
 *   - columna   : int (4 bytes)
 *   Total       : 200 bytes por registro
 *
 * Simplificado: guardamos cada campo con longitud fija usando bytes ASCII.
 */

public class TablaSimbolos {
    // Tamaños en bytes para cada campo (ASCII/1byte por char)
    private static final int TAM_LEXEMA  = 64;
    private static final int TAM_TIPO    = 32;
    private static final int TAM_LINEA   = 4;   // int 4 bytes
    private static final int TAM_COLUMNA = 4;   // int 4 bytes
    private static final int TAM_REGISTRO = TAM_LEXEMA + TAM_TIPO + TAM_LINEA + TAM_COLUMNA;

    private final String rutaArchivo;
    private RandomAccessFile raf;
    private int totalRegistros = 0;

    // Cache en memoria para mostrar en la interfaz
    private final List<EntradaTabla> entradas = new ArrayList<>();

    public TablaSimbolos(String rutaArchivo) {
        this.rutaArchivo = rutaArchivo;
    }

    /** Abre (o crea) el archivo de acceso aleatorio. */
    public void abrir() throws IOException {
        File f = new File(rutaArchivo);
        raf = new RandomAccessFile(f, "rw");
        // Calcular registros existentes
        totalRegistros = (int)(raf.length() / TAM_REGISTRO);
    }

    /** Limpia la tabla completamente (trunca el archivo). */
    public void limpiar() throws IOException {
        entradas.clear();
        if (raf != null) {
            raf.setLength(0);
            totalRegistros = 0;
        }
    }

    /**
     * Agrega un símbolo de forma secuencial al final del archivo.
     */
    public void agregarSecuencial(String lexema, TipoToken tipo, int linea, int columna) throws IOException {
        if (raf == null) throw new IOException("Tabla de símbolos no abierta.");

        // Verificar duplicados de palabras reservadas e identificadores
        // (no se duplican entradas con mismo lexema y tipo)
        for (EntradaTabla e : entradas) {
            if (e.getLexema().equals(lexema) && e.getTipo() == tipo) {
                return; // ya existe
            }
        }

        raf.seek((long) totalRegistros * TAM_REGISTRO);
        escribirCampo(lexema, TAM_LEXEMA);
        escribirCampo(tipo.name(), TAM_TIPO);
        raf.writeInt(linea);
        raf.writeInt(columna);

        entradas.add(new EntradaTabla(lexema, tipo, linea, columna));
        totalRegistros++;
    }

    /**
     * Lee un registro en la posición indicada (acceso aleatorio).
     */
    public EntradaTabla leerRegistro(int posicion) throws IOException {
        if (posicion < 0 || posicion >= totalRegistros)
            throw new IOException("Posición fuera de rango: " + posicion);

        raf.seek((long) posicion * TAM_REGISTRO);
        String lexema = leerCampo(TAM_LEXEMA).trim();
        String tipoStr = leerCampo(TAM_TIPO).trim();
        int linea = raf.readInt();
        int columna = raf.readInt();

        TipoToken tipo;
        try { tipo = TipoToken.valueOf(tipoStr); }
        catch (Exception e) { tipo = TipoToken.ERROR; }

        return new EntradaTabla(lexema, tipo, linea, columna);
    }

    public List<EntradaTabla> getEntradas() { return new ArrayList<>(entradas); }
    public int getTotalRegistros()          { return totalRegistros; }

    public void cerrar() {
        try { if (raf != null) raf.close(); }
        catch (IOException ignored) {}
    }

    // ── Helpers ───────────────────────────────────────────────────

    private void escribirCampo(String valor, int tamano) throws IOException {
        byte[] bytes = new byte[tamano];
        byte[] src = valor.getBytes("UTF-8");
        int len = Math.min(src.length, tamano);
        System.arraycopy(src, 0, bytes, 0, len);
        // Rellenar con espacios
        for (int i = len; i < tamano; i++) bytes[i] = ' ';
        raf.write(bytes);
    }

    private String leerCampo(int tamano) throws IOException {
        byte[] bytes = new byte[tamano];
        raf.readFully(bytes);
        return new String(bytes, "UTF-8");
    }

    // ── Clase interna EntradaTabla ────────────────────────────────

    public static class EntradaTabla {
        private final String lexema;
        private final TipoToken tipo;
        private final int linea;
        private final int columna;

        public EntradaTabla(String lexema, TipoToken tipo, int linea, int columna) {
            this.lexema = lexema;
            this.tipo = tipo;
            this.linea = linea;
            this.columna = columna;
        }

        public String getLexema()    { return lexema; }
        public TipoToken getTipo()   { return tipo; }
        public int getLinea()        { return linea; }
        public int getColumna()      { return columna; }
    }
}

