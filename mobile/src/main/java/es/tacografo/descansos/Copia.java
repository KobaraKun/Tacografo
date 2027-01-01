package es.tacografo.descansos;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.CRC32;

/** La copia de seguridad, en un archivo de texto. Primera linea «Descansos copia 1»; luego "cuando|fecha y hora", "app|version", una linea "donde|tipo|nombre|valor"
 *  por cada cosa guardada y, al final, "fin|suma" para saber que esta entera. Sin Android, para poder probarlo. */
final class Copia {
    static final String HEAD = "Descansos copia ";
    private static final int VERSION = 1;
    /** Lo que se copia. Lo demas es del momento (avisos, enlace con el reloj) y no pinta nada en otro movil. */
    static final List<String> MAIN = Arrays.asList("s", "compensados", "callado", "salida", "salidaPuesta", "salidaRuta", "rutas", "nombre", "turnos", "servicios", "dias", "vehiculos", "camiones",
            "modo", "coche", "cochePalabra", "cocheSolo", "familiaEnviado", "vacaciones", "vacacionesLab", "copiaCada", "ayuntamiento",
            "estiloColor", "estiloFondo", "estiloEsquinas", "estiloHora", "estiloLetra", "estiloTarjetas", "estiloWidget", "estiloFilas", "estiloAbrir", "estiloPaso", "estiloBarra", "estiloBarraColor", "estiloOculto", "estiloTurnos", "estiloCortos", "estiloCamion", "estiloFurgon", "estiloNoche", "estiloNocheDe", "estiloNocheA", "estiloReloj"), ALARM = Arrays.asList("segundos", "cada", "veces");

    LocalDateTime when;
    /** La version de la app con la que se hizo; vacia en las de antes de la 1.59. */
    String app = "";
    /** Hecha con una version posterior; o cortada o cambiada por el camino. */
    boolean newer, broken;
    final Map<String, Object> main = new TreeMap<>(), alarm = new TreeMap<>();

    private static String sum(String s) { CRC32 c = new CRC32(); c.update(s.getBytes(StandardCharsets.UTF_8)); return Long.toHexString(c.getValue()); }

    private static void put(StringBuilder b, String where, List<String> keys, Map<String, ?> all) {
        for (String k : keys) {
            Object v = all.get(k);
            String t = v instanceof String ? "S" : v instanceof Long ? "L" : v instanceof Integer ? "I" : v instanceof Boolean ? "B" : null;
            if (t != null) b.append(where).append('|').append(t).append('|').append(k).append('|').append(t.equals("S") ? Base64.getEncoder().encodeToString(((String) v).getBytes(StandardCharsets.UTF_8)) : v).append('\n');
        }
    }

    static String write(Map<String, ?> main, Map<String, ?> alarm, LocalDateTime now, String app) {
        StringBuilder b = new StringBuilder(HEAD + VERSION + "\ncuando|" + now.truncatedTo(ChronoUnit.MINUTES) + "\napp|" + app + "\n");
        put(b, "datos", MAIN, main);
        put(b, "alarma", ALARM, alarm);
        return b + "fin|" + sum(b.toString()) + "\n";
    }

    /** null si no es una copia. */
    static Copia read(String x) {
        String s = x.replace("\uFEFF", "").replace("\r\n", "\n");
        if (!s.startsWith(HEAD)) return null;
        Copia c = new Copia();
        try { c.newer = Integer.parseInt(s.substring(HEAD.length(), s.indexOf('\n')).trim()) > VERSION; } catch (RuntimeException e) { return null; }
        if (c.newer) return c;
        int end = s.lastIndexOf("\nfin|");
        if (end < 0 || !s.substring(end + 5).trim().equals(sum(s.substring(0, end + 1)))) { c.broken = true; return c; }
        Set<String> main = new HashSet<>(MAIN), alarm = new HashSet<>(ALARM);
        for (String l : s.substring(0, end).split("\n")) {
            String[] p = l.split("\\|", 4);
            try {
                if (p[0].equals("cuando")) c.when = LocalDateTime.parse(p[1]);
                if (p[0].equals("app")) c.app = p[1];
                if (p.length < 4) continue;
                Map<String, Object> to = p[0].equals("datos") && main.contains(p[2]) ? c.main : p[0].equals("alarma") && alarm.contains(p[2]) ? c.alarm : null;
                if (to == null) continue;
                to.put(p[2], p[1].equals("S") ? new String(Base64.getDecoder().decode(p[3]), StandardCharsets.UTF_8) : p[1].equals("L") ? (Object) Long.parseLong(p[3]) : p[1].equals("I") ? (Object) Integer.parseInt(p[3]) : (Object) Boolean.parseBoolean(p[3]));
            } catch (RuntimeException e) { c.broken = true; }
        }
        return c;
    }

    String text(String key) { Object v = main.get(key); return v instanceof String ? (String) v : ""; }
}
