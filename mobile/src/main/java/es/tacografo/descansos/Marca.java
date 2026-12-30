package es.tacografo.descansos;

/** Los colores de los dias en que no se trabaja: libre, vacaciones, baja y festivo. */
final class Marca {
    private static final int[] INK = {0xFF4CD08A, 0xFFF7CF5C, 0xFFFF9C9C, 0xFFCDB4FF}, FILL = {0x554CD08A, 0x4DF7CF5C, 0x4DFF7A7A, 0x559B7BFF},
            PAPER = {0xFFDDF3E4, 0xFFFFF1C9, 0xFFFFE0E0, 0xFFEAE1FF}, EDGE = {0xFFA9DDBB, 0xFFE8CD7A, 0xFFF0B0B0, 0xFFC9B6F2}, WRITE = {0xFF17713A, 0xFF7A5A00, 0xFFA32B2B, 0xFF5B3AA8};
    private static final int[] CELL = {R.drawable.dia_libre, R.drawable.dia_vacaciones, R.drawable.dia_baja, R.drawable.dia_festivo},
            NOW = {R.drawable.dia_libre_hoy, R.drawable.dia_vacaciones_hoy, R.drawable.dia_baja_hoy, R.drawable.dia_festivo_hoy};

    /** En pantalla: letras y fondo de la casilla. */
    static int ink(int mark) { return INK[mark]; }
    static int fill(int mark) { return FILL[mark]; }
    /** En papel: fondo, borde y letras. */
    static int paper(int mark) { return PAPER[mark]; }
    static int edge(int mark) { return EDGE[mark]; }
    static int write(int mark) { return WRITE[mark]; }
    /** En el widget. */
    static int cell(int mark, boolean today) { return (today ? NOW : CELL)[mark]; }

    private Marca() { }
}
