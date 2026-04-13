package org.example.compiladorb;
/**
 * Autómatas Finitos Deterministas (AFD) implementados manualmente.
 *
 *
 * AFD IDENTIFICADORES
 * Reglas:
 *   1. Debe iniciar con letra (a-z, A-Z) o guion bajo (_).
 *   2. Los caracteres siguientes pueden ser letras, dígitos o '_'.
 *   3. Longitud mínima: 1 carácter.
 *   4. Longitud máxima: 64 caracteres.
 *   5. No puede ser igual a una palabra reservada (se verifica aparte).
 *
 * Estados:
 *   q0 (inicial) ──letra|'_'──► q1 (aceptación)
 *   q1 ──letra|dígito|'_'──► q1 (aceptación)
 *   cualquier otro carácter en q0 → rechazo
 *
 * AFD NÚMEROS
 * Reconoce enteros y decimales.
 * Reglas:
 *   1. Entero: secuencia de uno o más dígitos (0-9).
 *   2. Decimal: dígitos, seguido de '.', seguido de al menos un dígito.
 *   3. No se permiten signos ni notación científica.
 *
 * Estados:
 *   q0 ──dígito──► q1 (acepta entero)
 *   q1 ──dígito──► q1 (acepta entero)
 *   q1 ──'.'   ──► q2
 *   q2 ──dígito──► q3 (acepta decimal)
 *   q3 ──dígito──► q3 (acepta decimal)
 *   cualquier otro → rechazo desde el estado actual
 *
 */

public class AFD {
    // AFD Identificadores

    /**
     * Verifica si la cadena es un identificador válido.
     * @return true si es reconocido por el AFD de identificadores.
     */

    public static boolean esIdentificador(String cadena) {
        if (cadena == null || cadena.isEmpty() || cadena.length() > 64) return false;

        // Estado q0: primer carácter debe ser letra o '_'
        char primero = cadena.charAt(0);
        if (!esLetra(primero) && primero != '_') return false;

        // Estado q1: caracteres siguientes: letra, dígito o '_'
        for (int i = 1; i < cadena.length(); i++) {
            char c = cadena.charAt(i);
            if (!esLetra(c) && !esDigito(c) && c != '_') return false;
        }
        return true; // q1 es estado de aceptación
    }

    // AFD Números

    public enum ResultadoNumero { ENTERO, DECIMAL, NO_NUMERO }

    /**
     * Determina si la cadena es un entero, decimal o no es número.
     */

    public static ResultadoNumero clasificarNumero(String cadena) {
        if (cadena == null || cadena.isEmpty()) return ResultadoNumero.NO_NUMERO;

        int estado = 0; // q0
        for (int i = 0; i < cadena.length(); i++) {
            char c = cadena.charAt(i);
            switch (estado) {
                case 0: // q0 inicial
                    if (esDigito(c)) estado = 1;
                    else return ResultadoNumero.NO_NUMERO;
                    break;
                case 1: // q1 leyendo entero
                    if (esDigito(c)) estado = 1;
                    else if (c == '.') estado = 2;
                    else return ResultadoNumero.NO_NUMERO;
                    break;
                case 2: // q2 después del punto, necesita dígito
                    if (esDigito(c)) estado = 3;
                    else return ResultadoNumero.NO_NUMERO;
                    break;
                case 3: // q3 leyendo decimal
                    if (esDigito(c)) estado = 3;
                    else return ResultadoNumero.NO_NUMERO;
                    break;
            }
        }
        if (estado == 1) return ResultadoNumero.ENTERO;
        if (estado == 3) return ResultadoNumero.DECIMAL;
        return ResultadoNumero.NO_NUMERO;
    }

    // Helpers

    public static boolean esLetra(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    public static boolean esDigito(char c) {
        return c >= '0' && c <= '9';
    }

}
