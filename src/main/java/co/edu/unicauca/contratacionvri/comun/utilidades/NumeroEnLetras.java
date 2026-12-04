package co.edu.unicauca.contratacionvri.comun.utilidades;

/**
 * Números enteros en letras, en mayúsculas y con tildes ("VEINTITRÉS", "CIENTO UNO"). Lo usa la columna
 * F del formulario F5.2 del SIRECI: "45 CUARENTA Y CINCO VECES".
 */
public final class NumeroEnLetras {

    private static final String[] HASTA_VEINTINUEVE = {
            "CERO", "UNO", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE", "OCHO", "NUEVE",
            "DIEZ", "ONCE", "DOCE", "TRECE", "CATORCE", "QUINCE", "DIECISÉIS", "DIECISIETE", "DIECIOCHO", "DIECINUEVE",
            "VEINTE", "VEINTIUNO", "VEINTIDÓS", "VEINTITRÉS", "VEINTICUATRO", "VEINTICINCO", "VEINTISÉIS",
            "VEINTISIETE", "VEINTIOCHO", "VEINTINUEVE"};
    private static final String[] DECENAS = {
            "", "", "", "TREINTA", "CUARENTA", "CINCUENTA", "SESENTA", "SETENTA", "OCHENTA", "NOVENTA"};
    private static final String[] CENTENAS = {
            "", "CIENTO", "DOSCIENTOS", "TRESCIENTOS", "CUATROCIENTOS", "QUINIENTOS", "SEISCIENTOS",
            "SETECIENTOS", "OCHOCIENTOS", "NOVECIENTOS"};

    private NumeroEnLetras() {
    }

    /**
     * Texto de la columna F del F5.2: "1 PRIMER VEZ" (así aparece en la lista del SIRECI),
     * "2 DOS VECES", "21 VEINTIÚN VECES", "31 TREINTA Y UN VECES". Nulo si no hay número.
     */
    public static String vecesSireci(Integer veces) {
        if (veces == null) {
            return null;
        }
        if (veces == 1) {
            return "1 PRIMER VEZ";
        }
        return veces + " " + apocopar(letras(veces)) + " VECES";
    }

    /** El número en letras, de 0 a 999.999. */
    public static String letras(int n) {
        if (n < 0 || n > 999_999) {
            throw new IllegalArgumentException("Número fuera de rango (0 a 999.999): " + n);
        }
        if (n < 1000) {
            return n == 0 ? HASTA_VEINTINUEVE[0] : hastaMil(n);
        }
        int miles = n / 1000;
        int resto = n % 1000;
        String textoMiles = miles == 1 ? "MIL" : apocopar(hastaMil(miles)) + " MIL";
        return resto == 0 ? textoMiles : textoMiles + " " + hastaMil(resto);
    }

    /** 1 a 999. */
    private static String hastaMil(int n) {
        if (n == 100) {
            return "CIEN";
        }
        int centenas = n / 100;
        int resto = n % 100;
        String texto = resto == 0 ? "" : hastaCien(resto);
        if (centenas == 0) {
            return texto;
        }
        return resto == 0 ? CENTENAS[centenas] : CENTENAS[centenas] + " " + texto;
    }

    /** 1 a 99. */
    private static String hastaCien(int n) {
        if (n < 30) {
            return HASTA_VEINTINUEVE[n];
        }
        int unidades = n % 10;
        return unidades == 0 ? DECENAS[n / 10] : DECENAS[n / 10] + " Y " + HASTA_VEINTINUEVE[unidades];
    }

    /** "UNO" pierde la última sílaba delante de un sustantivo: "UN VECES", "VEINTIÚN VECES", "VEINTIÚN MIL". */
    private static String apocopar(String texto) {
        if (texto.endsWith("VEINTIUNO")) {
            return texto.substring(0, texto.length() - "VEINTIUNO".length()) + "VEINTIÚN";
        }
        if (texto.endsWith("UNO")) {
            return texto.substring(0, texto.length() - 1);
        }
        return texto;
    }
}
