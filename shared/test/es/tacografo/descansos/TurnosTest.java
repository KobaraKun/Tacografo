package es.tacografo.descansos;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class TurnosTest {
    private static int n;
    private static void eq(String what, Object a, Object b) { n++; if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(what + ": " + a + " y no " + b); }

    private static List<Turnos.Shift> week(LocalDate m, String route, String... s) {
        List<Turnos.Shift> l = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            Turnos.Shift x = new Turnos.Shift(m.plusDays(i));
            x.route = route; x.free = s[i].isEmpty(); x.service = s[i];
            l.add(x);
        }
        return l;
    }

    private static String free(Turnos t, LocalDate m) { StringBuilder b = new StringBuilder(); for (int i = 0; i < 7; i++) b.append(t.on(m.plusDays(i)).free ? 'L' : '.'); return b.toString(); }

    public static void main(String[] a) throws Exception {
        ZoneId z = ZoneId.of("Europe/Madrid");
        LocalDate m = LocalDate.of(2027, 1, 4);
        Turnos t = new Turnos();
        t.merge(week(m, "4", "Mar", "Mar", "Mar", "Mar", "Mar", "", ""));
        t.merge(week(m.plusWeeks(1), "1", "2ª Faro", "1ª Faro", "2ª Faro", "", "", "1ª Faro", "Completo"));
        eq("sin horas", t.missingHours(m), true);
        t.services.get("1ª Faro").normal = 360; t.services.get("1ª Faro").saturday = 300;
        for (String s : new String[]{"Mar", "2ª Faro", "Completo"}) t.services.get(s).normal = 420;
        eq("con horas", t.missingHours(m), false);
        t = Turnos.parse(t.days(), t.services());
        eq("martes", t.minute(t.on(m.plusDays(8))), 360); eq("sabado", t.minute(t.on(m.plusDays(12))), 300); eq("libre", t.minute(t.on(m.plusDays(10))), -1);
        eq("ruta 2 prevista", free(t, m.plusWeeks(2)), ".LL...L"); eq("ruta 3 prevista", free(t, m.plusWeeks(3)), "......L"); eq("vuelve a la 4", t.on(m.plusWeeks(4)).route + free(t, m.plusWeeks(4)), "4.....LL");
        eq("previsto", t.on(m.plusWeeks(2)).expected, true); eq("antes no se sabe", t.on(m.minusDays(1)), null);
        // Un festivo no cambia la costumbre de la ruta.
        t.merge(week(m.minusWeeks(1), "3", "Mar", "Mar", "Mar", "Mar", "", "Mar", "")); eq("festivo", free(t, m.plusWeeks(3)), "......L");
        // Hora de un solo dia: se queda si el cuadrante corregido no cambia el servicio.
        t.on(m).minute = 333;
        t.merge(week(m, "4", "Mar", "", "Mar", "Mar", "Mar", "", "")); eq("se queda la hora", t.minute(t.on(m)), 333); eq("cambia el martes", t.on(m.plusDays(1)).free, true);
        String[] x = t.exits(m.plusDays(8), z).split("\n");
        eq("primera salida", x[0], m.plusDays(7).atTime(7, 0).atZone(z).toInstant().toEpochMilli() + "|1|1|0|2ª Faro|0");
        eq("salta los libres", x[3], m.plusDays(12).atTime(5, 0).atZone(z).toInstant().toEpochMilli() + "|1|1|0|1ª Faro|0");
        eq("prevista sin hora", x[5], m.plusDays(14).atStartOfDay(z).toInstant().toEpochMilli() + "|0|2|1||0");
        // Noche anterior: el lunes del cuadrante sale el domingo; a las 0:10 ya es el lunes. Y furgon, con cambio de un solo dia.
        Turnos v = new Turnos();
        v.merge(week(m, "4", "Mar", "Mar", "Noche", "Mar", "Mar", "", ""));
        Turnos.Hours q = v.services.get("Noche"), f = v.services.get("Mar");
        q.normal = 23 * 60 + 30; q.before = true; f.normal = 420; f.van = true;
        v.on(m.plusDays(1)).van = 0;
        v = Turnos.parse(v.days(), v.services());
        eq("la noche antes", v.start(v.on(m.plusDays(2))), m.plusDays(1).atTime(23, 30)); eq("de quien es la noche", v.at(m.plusDays(1).atTime(23, 10)).service, "Noche");
        eq("furgon", v.van(v.on(m)), true); eq("ese dia camion", v.van(v.on(m.plusDays(1))), false); eq("noche en camion", v.van(v.on(m.plusDays(2))), false);
        x = v.exits(m, z).split("\n"); eq("furgon 1", x[0].endsWith("|Mar|1"), true); eq("furgon cambiado 2", x[1].endsWith("|Mar|2"), true); eq("camion 0", x[2].endsWith("|Noche|0"), true);
        eq("sale el martes", x[2].split("\\|")[0], m.plusDays(1).atTime(23, 30).atZone(z).toInstant().toEpochMilli() + "");
        v.on(m.plusDays(2)).minute = 10; eq("a las 0:10 es el mismo dia", v.start(v.on(m.plusDays(2))), m.plusDays(2).atTime(0, 10));
        v.merge(week(m, "4", "Mar", "Mar", "Noche", "Mar", "Mar", "", "")); eq("el cambio se queda", v.van(v.on(m.plusDays(1))), false);
        eq("formato de la 1.34", Turnos.parse("2027-01-04|4|0|-1|Mar", "420|-1|Mar").minute(Turnos.parse("2027-01-04|4|0|-1|Mar", "420|-1|Mar").on(m)), 420);
        eq("basura", Turnos.parse("x|y\n\n2027-99-99|1|0|-1|a", "a|b|c").days.size(), 0);
        eq("mismo servicio", Cuadrante.same("1ª Faro y Molino", "1a Faro y Mollno"), true); eq("otro numero", Cuadrante.same("1ª Faro y Molino", "2ª Faro y Molino"), false); eq("otro servicio", Cuadrante.same("Norte", "Pequeños Norte"), false);
        for (String s : new String[]{"1a Faro", "1° Faro", "1º Faro", "19 Faro", "1 Faro", "1ª Faro"}) eq("ordinal " + s, Cuadrante.tidy(s), "1ª Faro");
        List<Cuadrante.Word> page = new ArrayList<>();
        for (String s : "Norte Norte Norte Norte Norta Faro Faro Faro".split(" ")) page.add(new Cuadrante.Word(s, 0, 0, 9, 9));
        eq("letra cortada", Cuadrante.spell("1ª Faro-Norta", page), "1ª Faro-Norte"); eq("palabra sola", Cuadrante.spell("Moro", page), "Moro");
        eq("sin ordinal", Cuadrante.tidy("Mar-Norte |"), "Mar-Norte");
        eq("y pegada", Turnos.tidy("1ª Faroy Molino") + Turnos.tidy("1ª Faro y Molino") + Turnos.tidy("Mar-Rey Norte"), "1ª Faro y Molino1ª Faro y MolinoMar-Rey Norte");
        Turnos glued = Turnos.parse("2027-01-04|3|0|-1|1ª Faroy Molino|-1\n", "480|-1|1ª Faroy Molino|\n-1|-1|1ª Faro y Molino|\n");
        eq("se arregla lo guardado", glued.minute(glued.on(LocalDate.of(2027, 1, 4))) + " " + glued.services.size(), "480 1");
        // Dia libre o de trabajo: lunes 4 trabaja, martes 5 libra y el miercoles 6 sale la noche antes.
        Turnos w = Turnos.parse("2027-01-04|3|0|-1|Faro|-1\n2027-01-05|3|1|-1||-1\n2027-01-06|3|0|-1|Norte|-1\n", "480|-1|Faro|\n1410|-1|Norte|n\n");
        LocalDate mon = LocalDate.of(2027, 1, 4), tue = mon.plusDays(1);
        eq("dia de trabajo", w.work(false, mon.atTime(0, 1)) + " " + w.work(false, mon.atTime(22, 0)), "1 1");
        eq("dia libre", w.work(false, tue.atTime(0, 1)) + " " + w.work(false, tue.atTime(21, 29)), "0 0"); eq("si se trabaja, manda", w.work(true, tue.atTime(9, 0)), 1);
        eq("sale esta noche", w.work(false, tue.atTime(21, 30)), 1); eq("sin cuadrante", new Turnos().work(false, mon.atTime(9, 0)), -1);
        eq("cuando mirar", w.change(mon.atTime(9, 0)) + " " + w.change(tue.atTime(9, 0)) + " " + w.change(tue.atTime(22, 0)), "2027-01-05T00:00 2027-01-05T21:30 2027-01-06T00:00");
        eq("semanas del cuadrante", w.sure(mon) + " " + w.sure(mon.plusDays(7)) + " " + w.sure(mon.minusDays(7)), "true false false");
        // La hoja para casa: la semana del 4, la del 11 y, tras un hueco, la del 25, que no entra.
        Turnos h = Turnos.parse(w.days() + "2027-01-11|1|0|-1|Lago|-1\n2027-01-12|1|0|-1|Lago|-1\n2027-01-25|1|0|-1|Faro|-1\n", w.services());
        eq("semanas de la hoja", h.sheet(tue) + "" + h.sheet(LocalDate.of(2027, 1, 1)) + h.sheet(LocalDate.of(2027, 2, 9)), "[2027-01-04, 2027-01-11][2027-01-04, 2027-01-11][]");
        eq("sin hora en la hoja", h.noHour(h.sheet(tue), tue) + "" + h.noHour(h.sheet(tue), LocalDate.of(2027, 1, 13)), "[Lago][]");
        eq("noche de antes", h.eve(h.on(tue.plusDays(1))) + "|" + h.eve(h.on(mon)) + "|" + h.eve(h.on(tue)), "martes noche||");
        // Lo que se manda a la familia: sin rutas, furgones ni matriculas, y con la hora y la noche de antes.
        h.services.get("Norte").plate = "1234 BCD"; h.services.get("Norte").van = true;
        String sent = Familia.write(h, tue, "Ana|x", tue.atTime(18, 5));
        eq("sin matriculas", sent.contains("BCD") || sent.contains("f|"), false); eq("cabecera", sent.startsWith("Descansos familia 1\nde|Ana x\ncuando|2027-01-05T18:05\n"), true);
        Familia g = Familia.read("\uFEFF" + sent.replace("\n", "\r\n"));
        eq("de quien y cuantos", g.name + " " + g.t.days.size() + " " + g.t.days.lastKey(), "Ana x 6 2027-01-25");
        eq("la hora", g.t.minute(g.t.days.get(mon)) + " " + g.t.eve(g.t.days.get(tue.plusDays(1))) + " " + g.t.on(mon.plusWeeks(1).plusDays(4)), "480 martes noche null");
        eq("nada que mandar", Familia.write(new Turnos(), tue, "", tue.atTime(9, 0)), ""); eq("otro archivo", Familia.read("Descansos turnos 1\ndia|2027-01-04"), null); eq("basura", Familia.read("Descansos familia 1\ndia|x|1\ndia"), null); eq("version nueva", Familia.read("Descansos familia 2\n").newer, true);
        eq("igual", Familia.stale(sent, h, tue), false); eq("sin enviar nunca", Familia.stale("", h, tue), false); eq("la semana que viene, igual", Familia.stale(sent, h, mon.plusWeeks(1)), false);
        h.on(mon).minute = 300; eq("un dia ya pasado", Familia.stale(sent, h, tue), false);
        h.on(tue.plusDays(1)).minute = 1400; eq("cambia una hora", Familia.stale(sent, h, tue), true); h.on(tue.plusDays(1)).minute = -1;
        Turnos.Hours lake = new Turnos.Hours(); lake.normal = 420; h.services.put("Lago", lake); eq("se pone una hora que faltaba", Familia.stale(sent, h, tue), true);
        // Lo pasado se conserva y, desde el primer dia que llega, manda lo nuevo.
        Turnos had = Turnos.parse("2027-01-02|1|0|-1|Viejo|-1\n2027-01-04|1|1|-1||-1\n2027-01-20|1|1|-1||-1\n", "600|-1|Viejo|\n"), mix = g.over(had);
        eq("se juntan", mix.days.size() + " " + mix.days.get(LocalDate.of(2027, 1, 2)).service + " " + mix.minute(mix.days.get(LocalDate.of(2027, 1, 2))) + " " + mix.days.get(mon).service, "7 Viejo 600 Faro");
        // Vacaciones, baja y festivos: del 5 al 10 encima del cuadrante, y otras lejos.
        Turnos k = Turnos.parse("2027-01-04|3|0|-1|Faro|-1\n2027-01-05|3|0|-1|Norte|-1\n2027-01-06|3|1|-1||-1\n2027-01-07|3|0|-1|Faro|-1\n2027-01-08|3|0|-1|Faro|-1\n2027-01-09|3|1|-1||-1\n2027-01-10|3|1|-1||-1\n", "480|-1|Faro|\n");
        String kept = k.days();
        k.mark(tue, LocalDate.of(2027, 1, 10), 1); k.mark(LocalDate.of(2027, 1, 7), LocalDate.of(2027, 1, 7), 3); k.mark(LocalDate.of(2027, 7, 5), LocalDate.of(2027, 7, 18), 1); k.mark(LocalDate.of(2027, 1, 19), LocalDate.of(2027, 1, 20), 2);
        k = Turnos.parse(k.days(), k.services());
        eq("marcados", k.on(tue).title() + " " + k.on(tue).brief() + " " + k.on(tue).mark() + k.on(LocalDate.of(2027, 1, 7)).mark() + k.on(LocalDate.of(2027, 1, 19)).mark() + k.on(mon).mark(), "Vacaciones Vacac. 1320");
        eq("vacaciones del año", k.holidays(2027, false) + " " + k.holidays(2027, true) + " " + k.holidays(2028, false), "19 13 0");
        eq("el giro sigue", k.on(LocalDate.of(2027, 1, 18)).route + k.on(LocalDate.of(2027, 1, 21)).route + k.on(LocalDate.of(2027, 1, 25)).route, "112"); eq("una semana marcada a medias no es del cuadrante", k.sure(LocalDate.of(2027, 1, 18)) + " " + k.sure(LocalDate.of(2027, 7, 5)) + " " + k.sure(mon), "false true true");
        List<Turnos.Shift> again = new ArrayList<>();
        for (Turnos.Shift q2 : Turnos.parse(kept.replace("|Norte|", "|Lago|"), "").days.values()) again.add(k.under(q2));
        k.merge(again); eq("leer otra vez el cuadrante no las borra", k.on(tue).title() + " " + k.on(mon).title() + " " + k.days.lastKey(), "Vacaciones Faro 2027-07-18");
        k.mark(mon, LocalDate.of(2027, 12, 31), -1); eq("quitar la marca", k.days(), kept.replace("|Norte|", "|Lago|"));
        // La copia de seguridad.
        java.util.Map<String, Object> m1 = new java.util.HashMap<>(), m2 = new java.util.HashMap<>();
        m1.put("turnos", kept); m1.put("s", "1:5;3:9;"); m1.put("nombre", "Ana | ñ\nx"); m1.put("salida", 1234567890123L); m1.put("modo", true); m1.put("clave", "secreta"); m1.put("v", 9L); m2.put("cada", 5); m2.put("raro", 1);
        String safe = Copia.write(m1, m2, tue.atTime(18, 5, 33), "1.59");
        Copia cp = Copia.read("\uFEFF" + safe.replace("\n", "\r\n"));
        eq("vuelve igual", cp.broken + " " + cp.when + " " + cp.text("turnos").equals(kept) + " " + cp.text("nombre").equals("Ana | ñ\nx") + " " + cp.main.get("salida") + " " + cp.main.get("modo") + " " + cp.alarm, "false 2027-01-05T18:05 true true 1234567890123 true {cada=5}");
        eq("sin lo del momento", cp.main.containsKey("clave") || cp.main.containsKey("v") || safe.contains("clave"), false);
        eq("con que version", cp.app, "1.59"); eq("las de antes no la llevan", Copia.read(Copia.HEAD + "1\ncuando|2027-01-05T18:05\nfin|0\n").app, "");
        // Los festivos que trae la app.
        String fs = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("mobile/src/main/res/raw/festivos.txt")), java.nio.charset.StandardCharsets.UTF_8);
        Festivos fe = Festivos.parse(fs);
        int f26 = 0, f27 = 0, odd = 0; for (LocalDate fd : fe.days.keySet()) { if (fd.getYear() == 2026) f26++; if (fd.getYear() == 2027) f27++; if (fd.getDayOfWeek().getValue() == 7) odd++; }
        for (String ft : fe.towns("a", 999)) { fe.town = ft; for (LocalDate fd : fe.of(ft)) if (fe.days.containsKey(fd) || fd.getDayOfWeek().getValue() == 7) odd++; if (fe.of(ft).size() != 2) odd++; }
        fe.town = ""; eq("festivos", f26 + " " + f27 + " " + fe.count() + " " + odd, "12 12 313 0");
        eq("Reyes y un dia normal", fe.on(LocalDate.of(2027, 1, 6)) + "|" + fe.on(LocalDate.of(2027, 1, 7)) + "|" + fe.on(LocalDate.of(2027, 2, 9)), "Reyes||");
        fe.town = "Lugo"; eq("el local", fe.on(LocalDate.of(2027, 2, 9)) + "|" + fe.on(LocalDate.of(2027, 10, 5)), "Festivo local|Festivo local");
        eq("buscar", fe.towns("coru", 5) + " " + fe.towns("ribadeo", 5) + " " + fe.towns("", 5), "[A Coruña] [Ribadeo] []");
        eq("sin publicar, los de siempre", fe.known(2028) + " " + fe.on(LocalDate.of(2028, 4, 14)) + " " + fe.on(LocalDate.of(2028, 12, 25)), "false Viernes Santo Navidad");
        eq("pascua", Festivos.easter(2026) + " " + Festivos.easter(2027) + " " + Festivos.easter(2030), "2026-04-05 2027-03-28 2030-04-21");
        eq("a medias no vale", Festivos.parse(fs.substring(0, 60)), null); eq("ni otra cosa", Festivos.parse("<html>"), null);
        eq("cortada", Copia.read(safe.substring(0, safe.length() - 40)).broken, true); eq("cambiada", Copia.read(safe.replace("datos|B|modo|true", "datos|B|modo|false")).broken, true);
        eq("otra cosa", Copia.read("hola"), null); eq("de otra version", Copia.read("Descansos copia 2\nx").newer, true);
        // Las semanas previstas dicen lo que suele tocar en esa ruta ese dia; si cambia siempre, nada.
        StringBuilder gb = new StringBuilder(); String[][] wk = {{"Faro", "Mar", "A"}, {"Faro", "Lago", "B"}, {"Mar", "Lago", "C"}}; LocalDate g0 = LocalDate.of(2026, 10, 5);
        for (int gw = 0; gw < 12; gw++) for (int gq = 0; gq < 3; gq++) gb.append(g0.plusDays(7 * gw + gq)).append('|').append(gw % 4 + 1).append("|0|-1|").append(gw % 4 == 0 ? wk[gw / 4][gq] : "Otro").append("|-1\n");
        Turnos gt = Turnos.parse(gb.toString(), "480|-1|Faro|\n"); LocalDate g1 = g0.plusWeeks(12);
        eq("posible", gt.on(g1).route + gt.on(g1).expected + gt.on(g1).maybe + gt.on(g1).seen + gt.on(g1).of, "1trueFaro23"); eq("el martes", gt.on(g1.plusDays(1)).maybe, "Lago"); eq("cambia siempre", gt.on(g1.plusDays(2)).maybe, "");
        eq("no es un turno de verdad", gt.on(g1).service + gt.minute(gt.on(g1)) + gt.sure(g1), "-1false"); eq("titulo", gt.on(g1).title(), "Posiblemente Faro"); eq("ultimo dia", gt.last(), g0.plusDays(79));
        gt.mark(g0.plusDays(90), g0.plusDays(91), 1); eq("unas vacaciones no alargan el cuadrante", gt.last(), g0.plusDays(79));
        // La salida puesta a mano en Hoy pasa al turno de ese dia. El miercoles sale el martes por la noche.
        Turnos o = Turnos.parse("2027-01-04|3|0|-1|Faro|-1\n2027-01-05|3|0|-1|Faro|-1\n2027-01-06|3|0|-1|Norte|-1\n2027-01-07|3|1|-1||-1\n2027-01-08|3|0|-1|Lago|-1\n", "480|-1|Faro|\n1410|-1|Norte|n\n");
        LocalDate wed = tue.plusDays(1);
        eq("a las 9", o.move(tue.atTime(9, 0)) + " " + o.minute(o.on(tue)) + " " + o.minute(o.on(mon)) + " " + o.moved(tue.atTime(9, 0)), "true 540 480 true");
        o.unmove(tue.atTime(9, 0)); eq("la de siempre", o.on(tue).minute + " " + o.moved(tue.atTime(8, 0)), "-1 false");
        eq("a su hora no apunta nada", o.move(tue.atTime(8, 0)) + " " + o.on(tue).minute, "true -1");
        eq("la noche antes", o.move(tue.atTime(22, 45)) + " " + o.minute(o.on(wed)) + " " + o.on(tue).minute, "true 1365 -1"); eq("sale", o.start(o.on(wed)), tue.atTime(22, 45));
        eq("en un dia libre", o.move(LocalDate.of(2027, 1, 7).atTime(9, 0)), false); eq("sin hora de siempre", o.move(LocalDate.of(2027, 1, 8).atTime(6, 30)) + " " + o.minute(o.on(LocalDate.of(2027, 1, 8))), "true 390");
        Turnos hv = Turnos.parse("2027-01-04|3|0|-1|Faro|-1\n2027-01-08|3|1|-1|Vacaciones|-1\n2027-01-09|3|1|-1||-1\n2027-01-10|3|1|-1|Vacaciones|-1\n2027-01-11|3|0|-1|Faro|-1\n2027-01-20|3|1|-1|Vacaciones|-1\n", "");
        eq("las primeras vacaciones", hv.holiday(mon)[0] + " " + hv.holiday(mon)[1], "2027-01-08 2027-01-10"); eq("en medio", hv.holiday(LocalDate.of(2027, 1, 9))[1], LocalDate.of(2027, 1, 10)); eq("no hay", hv.holiday(LocalDate.of(2027, 1, 21)), null);
        eq("sin cuadrante", new Turnos().move(tue.atTime(9, 0)), false);
        System.out.println(n + " comprobaciones correctas");
    }
}
