package es.tacografo.descansos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class DiasTest {
    private static int n;
    private static final ZoneId Z = ZoneId.of("Europe/Madrid");
    private static void eq(String what, Object a, Object b) { n++; if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(what + ": " + a + " y no " + b); }
    private static long ms(LocalDateTime t) { return t.atZone(Z).toInstant().toEpochMilli(); }
    private static Card.Vehicle use(LocalDateTime a, LocalDateTime b, String plate) { return new Card.Vehicle(ms(a), ms(b), plate); }
    private static String names(Dias d, LocalDate today) { StringBuilder b = new StringBuilder(); for (Dias.Vehicle v : d.list(today)) b.append(v.plate).append(v.van ? "*" : "").append(','); return b.toString(); }

    public static void main(String[] a) {
        LocalDate m = LocalDate.of(2027, 1, 4);
        eq("con espacio", Dias.plate("1234bcd"), "1234 BCD"); eq("con guion", Dias.plate(" 1234-BCD "), "1234 BCD"); eq("solo letras", Dias.plate("bcd"), "BCD");
        eq("letras", Dias.letters("1234 BCD"), "BCD"); eq("otra", Dias.letters("C1234XX"), "C1234XX"); eq("sin apuntar", Dias.letters(Dias.NONE), "");
        eq("el mismo", Dias.same("BCD", "1234 BCD"), true); eq("otro numero", Dias.same("4321 BCD", "1234 BCD"), false); eq("nada", Dias.same("1234 BCD", ""), false);

        Turnos t = new Turnos();
        List<Turnos.Shift> l = new ArrayList<>();
        String[] w = {"Mar", "Faro", "Noche", "Mar", "Faro", "", ""};
        for (int i = 0; i < 7; i++) { Turnos.Shift s = new Turnos.Shift(m.plusDays(i)); s.route = "4"; s.free = w[i].isEmpty(); s.service = w[i]; l.add(s); }
        t.merge(l);
        t.services.get("Mar").normal = 420; t.services.get("Mar").van = true; t.services.get("Mar").plate = "FGH"; t.services.get("Faro").normal = 480;
        Turnos.Hours q = t.services.get("Noche"); q.normal = 23 * 60 + 30; q.before = true;
        t = Turnos.parse(t.days(), t.services());
        eq("se guarda el de siempre", t.services.get("Mar").plate, "FGH"); eq("sin poner", t.services.get("Faro").plate, "");
        eq("formato de la 1.36", Turnos.parse("", "420|-1|Mar|f").services.get("Mar").van, true);

        eq("de dia", t.day(m.atTime(6, 50)), m); eq("la noche antes", t.day(m.plusDays(1).atTime(23, 27)), m.plusDays(2)); eq("tarde sin noche", t.day(m.atTime(20, 0)), m);

        List<Card.Vehicle> card = new ArrayList<>();
        card.add(use(m.plusDays(1).atTime(8, 0), m.plusDays(1).atTime(17, 0), "1234BCD"));
        card.add(use(m.plusDays(1).atTime(23, 40), m.plusDays(2).atTime(9, 0), "1234 BCD"));
        Dias d = Dias.parse("", "", card, t, Z);
        eq("para el reloj, cada salida con el suyo", d.worn(m.plusDays(1), t, Z), ms(m.atTime(7, 0)) + "|FGH\n" + ms(m.plusDays(1).atTime(8, 0)) + "|BCD\n"
                + ms(m.plusDays(1).atTime(23, 30)) + "|BCD\n" + ms(m.plusDays(3).atTime(7, 0)) + "|FGH\n");
        eq("mismas horas que las salidas", t.exits(m.plusDays(1), Z).contains(ms(m.plusDays(1).atTime(23, 30)) + "|1|"), true);
        eq("la tarjeta", d.known(m.plusDays(1)), "1234 BCD"); eq("la noche es del miercoles", d.known(m.plusDays(2)), "1234 BCD"); eq("el lunes no", d.known(m), "");
        eq("el de siempre", d.of(m, t), "FGH"); eq("sin saber", d.of(m.plusDays(4), t), ""); eq("libre", d.of(m.plusDays(5), t), "");

        d.add("FGH", true); d.add("JKL", false);
        d.day(m).plate = "FGH"; d.day(m).extra = 90; d.day(m).note = "una|nota\nlarga"; d.day(m.plusDays(3)).plate = "";
        d = Dias.parse(d.days(), d.own(), card, t, Z);
        eq("vuelve igual", d.days.get(m).note + d.days.get(m).extra + d.known(m), "una nota larga90FGH"); eq("los vacios no se guardan", d.days.size(), 1);
        eq("primero el mas usado", names(d, m.plusDays(4)), "1234 BCD,FGH*,JKL,");
        d.add("BCD", false); eq("no se repite", names(d, m.plusDays(4)), "1234 BCD,FGH*,JKL,");
        d.hide("JKL"); d.hide("1234 BCD"); eq("quitados", names(d, m.plusDays(4)), "FGH*,"); eq("siguen quitados", names(Dias.parse(d.days(), d.own(), card, t, Z), m.plusDays(4)), "FGH*,");

        // Lo elegido vale hasta que la tarjeta dice otra cosa.
        d.day(m.plusDays(1)).plate = "JKL"; eq("manda lo elegido", d.known(m.plusDays(1)), "JKL"); d.read(card, t, Z); eq("y luego la tarjeta", d.known(m.plusDays(1)), "1234 BCD");
        // Editar un vehiculo lo cambia en todas partes.
        Dias f = Dias.parse("2027-01-04|BCX|60|\n", "BCX|0\nFGH|1", new ArrayList<>(), t, Z);
        f.edit("BCX", "BCZ", false, java.util.Arrays.asList("Faro"), t, m.plusDays(1));
        eq("cambia la lista", names(f, m.plusDays(4)), "BCZ,FGH*,"); eq("y el dia", f.known(m) + f.days.get(m).extra, "BCZ60"); eq("y el servicio", t.services.get("Faro").plate + t.services.get("Mar").plate, "BCZFGH");
        f.edit("BCZ", "9876 BCZ", true, java.util.Arrays.asList("Faro"), t, m.plusDays(1));
        eq("entera y furgon", names(f, m.plusDays(4)) + t.services.get("Faro").van, "9876 BCZ*,FGH*,true"); eq("se guarda", names(Dias.parse(f.days(), f.own(), new ArrayList<>(), t, Z), m.plusDays(4)), "9876 BCZ*,FGH*,");
        f.edit("", "BCZ", false, new ArrayList<>(), t, m.plusDays(1)); eq("repetido no se duplica", names(f, m.plusDays(4)), "9876 BCZ,FGH*,"); eq("deja de ser el de siempre", t.services.get("Faro").plate, "");
        f.drop("FGH", t); eq("fuera", names(f, m.plusDays(4)) + t.services.get("Mar").plate, "9876 BCZ,"); eq("el dia se queda", f.known(m), "9876 BCZ");
        t.services.get("Mar").plate = "FGH"; t.services.get("Faro").van = false;
        // La tarjeta puesta varios dias: los libres no cuentan.
        List<Card.Vehicle> two = new ArrayList<>(); two.add(use(m.plusDays(3).atTime(8, 0), m.plusDays(6).atTime(3, 0), "1234 BCD"));
        eq("varios dias", Dias.dates(two.get(0), t, Z), "[2027-01-07, 2027-01-08]");

        eq("mes hasta hoy", java.util.Arrays.toString(d.month(m.withDayOfMonth(1), m.plusDays(3), t)), "[4, 2, 90]");
        Dias w2 = Dias.parse("", "", card, t, Z); t.services.get("Faro").van = true; eq("la tarjeta quita el furgon", w2.read(card, t, Z) + " " + t.van(t.on(m.plusDays(1))) + " " + t.van(t.on(m.plusDays(4))), "true false true"); t.services.get("Faro").van = false;
        eq("mes por venir", d.month(m.withDayOfMonth(1), m.minusDays(20), t)[0] > 15, true);
        // Cambiar de vehiculo cambia el dia.
        eq("ya iba en furgon", t.drive(m, true), false); eq("hoy camion", t.drive(m, false), true); eq("van 0", t.van(t.on(m)), false); eq("vuelve", t.drive(m, true) && t.on(m).van == -1, true);
        eq("libre con camion no toca nada", t.drive(m.plusDays(5), false), false); eq("libre con furgon", t.drive(m.plusDays(5), true) && t.van(t.on(m.plusDays(5))), true); eq("no pide hora", t.missingHours(m.plusDays(5)), false);
        Turnos none = new Turnos(); eq("sin cuadrante", none.drive(m, true) && none.van(none.on(m)), true);
        eq("corto", Dias.brief("Mar"), "Mar"); eq("primera", Dias.brief("1ª Hospital y Faro"), "1ª Hosp."); eq("con guiones", Dias.brief("Sta-Pontedeume-Mar"), "Sta-Pon."); eq("dos palabras", Dias.brief("Pequeños Mar"), "P. Mar"); eq("una larga", Dias.brief("Pontedeume"), "Pontede.");
        // Volcar turnos de otra app.
        Turnos o = Turnos.parse("2027-01-04|3|0|430|1ª Faro y Molino|-1\n2027-01-05|3|1|-1||-1\n2027-01-07|3|0|-1|Mar|-1\n", "420|-1|1ª Faro y Molino|\n480|-1|Mar||\n");
        Dias mine = Dias.parse("2027-01-04||30|ya escrita\n", "", java.util.Arrays.asList(new Card.Vehicle(ms(m.atTime(7, 0)), ms(m.atTime(15, 0)), "1234BCD")), o, Z);
        Volcado v = Volcado.read("\uFEFFDescansos turnos 1\r\nvehiculo|1234 BCD|camion\r\nvehiculo|5678FGH|furgon\r\ndia|2027-01-03|2|0|1º Faro y Molino|5678 FGH|60|\r\n"
                + "dia|2027-01-04|3|0|1ª Faro y Molino|5678 FGH|90|otra\r\ndia|2027-01-05|3|0|Lago|1234 BCD|0|\r\ndia|2027-01-07|3|1|||0|\r\ndia|2027-01-08|3|1|||0|\r\nroto|x\r\ndia|mal\r\n");
        eq("lee", v.days.size() + " " + v.plates() + " " + v.extra(), "5 3 150");
        v.pour(o, mine, m.plusDays(2));
        LocalDate m0 = m.minusDays(1);
        eq("dia nuevo, mismo servicio", o.on(m0).service + mine.known(m0) + mine.days.get(m0).extra + mine.van(m0, o) + o.van(o.on(m0)), "1ª Faro y Molino5678 FGH60truetrue");
        eq("la tarjeta y lo escrito mandan", mine.known(m) + mine.days.get(m).extra + mine.days.get(m).note + o.minute(o.on(m)), "1234 BCD30ya escrita430");
        eq("lo pasado, como en el archivo", o.on(m.plusDays(1)).service + mine.known(m.plusDays(1)), "Lago1234 BCD");
        eq("lo que viene, el cuadrante", o.on(m.plusDays(3)).free, false); eq("y se rellena lo que falta", o.on(m.plusDays(4)).free, true);
        String once = o.days() + mine.days() + mine.own(); v.pour(o, mine, m.plusDays(2)); eq("dos veces, igual", o.days() + mine.days() + mine.own(), once);
        Volcado.read("Descansos turnos 1\nhecho|2027-01-04\ndia|2027-01-07|3|1|||0|\n").pour(o, mine, m.plusDays(9)); eq("lo previsto no pisa el cuadrante", o.on(m.plusDays(3)).free, false);
        eq("otro archivo", Volcado.read("hola"), null);
        // La matricula en el nombre del Bluetooth.
        Dias bt = Dias.parse("", "BCD|0\n5678 FGH|1\nJKL|0\n", new ArrayList<>(), t, Z);
        eq("entera, junta", bt.heard("Lago 1234BCD", "lago", m), "1234 BCD"); eq("con espacios", bt.heard("LAGO 5678 FGH", "Lago", m), "5678 FGH"); eq("nuevo de la empresa", bt.heard("Lago-9999 XYZ", "LAGO", m), "9999 XYZ");
        eq("solo las letras", bt.heard("Lago jkl", "lago", m), "JKL"); eq("sin matricula", bt.heard("Lago camión", "lago", m), ""); eq("de fabrica", bt.heard("Radio Manos Libres", "lago", m), null);
        eq("conocido sin la palabra", bt.heard("1234 BCD", "lago", m), "1234 BCD"); eq("ajeno", bt.heard("Coche 4321 ZZZ", "lago", m), null); eq("dentro de otra", bt.heard("Villago 4321 ZZZ", "lago", m), null); eq("sin palabra", bt.heard("Lago 9999 XYZ", "", m), null);
        // Horas extra por turno y el total, para la nomina.
        Dias ex = Dias.parse("2027-01-04||90|\n2027-01-05||60|\n2027-01-07||120|\n2027-01-08||30|\n2027-02-01||600|\n", "", new ArrayList<>(), o, Z);
        o = Turnos.parse("2027-01-04|3|0|-1|Faro|-1\n2027-01-05|3|1|-1||-1\n2027-01-07|3|0|-1|Mar|-1\n2027-01-08|3|0|-1|Faro|-1\n", "");
        eq("extras por turno", ex.extras(m, m.plusDays(28), o).toString(), "{Faro=120, Mar=120, En día libre=60}"); eq("suman", Dias.total(ex.extras(m, m.plusDays(28), o)), 300);
        eq("una semana sin", ex.extras(m.plusDays(7), m.plusDays(14), o).size(), 0); eq("fuera del cuadrante, la ruta prevista", ex.extras(m.plusDays(28), m.plusDays(40), o).toString(), "{Ruta 3=600}");
        Dias.SHORT.put("1ª Faro y Molino", "Faro 1"); eq("nombre corto a mano", Dias.brief("1ª Faro y Molino") + " " + Dias.brief("2ª Faro y Molino"), "Faro 1 2ª Faro"); Dias.SHORT.clear();
        // Dos vehiculos el mismo dia.
        Dias dv = Dias.parse("", "BCD|0\nGHJ|1\n", new ArrayList<>(), o, Z);
        dv.fix(m, "BCD"); eq("uno, como siempre", dv.days(), "2027-01-04|BCD|0|\n");
        dv.change(m, "GHJ", 720); eq("el segundo no borra el primero", dv.days(), "2027-01-04|BCD,GHJ@720@|0|\n"); eq("el de ahora", dv.known(m) + dv.marks(m), "GHJ[BCD, GHJ]");
        dv = Dias.parse(dv.days(), dv.own(), new ArrayList<>(), o, Z);
        eq("con sus horas", dv.spans(m, 480, 960).get(0).hours() + ", " + dv.spans(m, 480, 960).get(1).hours(), "08:00 a 12:00, 12:00 a 16:00"); eq("sin acabar", dv.spans(m, 480, Dias.NO).get(1).hours(), "desde las 12:00");
        eq("cuenta como furgon", dv.van(m, o), true); eq("los dos cuentan", names(dv, m.plusDays(1)), "BCD,GHJ*,");
        dv.fix(m, "BCD"); eq("corregir junta", dv.days(), "2027-01-04|BCD|0|\n"); dv.change(m, "GHJ", 720); dv.edit("GHJ", "JKL", true, new ArrayList<>(), o, m.plusDays(1)); eq("editar", dv.days(), "2027-01-04|BCD,JKL@720@|0|\n");
        java.util.List<Card.Vehicle> cv = java.util.Arrays.asList(new Card.Vehicle(ms(m.atTime(8, 5)), ms(m.atTime(12, 0)), "1234BCD"), new Card.Vehicle(ms(m.atTime(12, 10)), ms(m.atTime(16, 0)), "5678FGH"));
        Dias dc = Dias.parse("2027-01-04|JKL|0|\n", "", cv, o, Z); dc.read(cv, o, Z);
        eq("la tarjeta, los dos camiones", dc.uses(m).get(0).plate + " " + dc.uses(m).get(0).hours() + ", " + dc.uses(m).get(1).plate + " " + dc.uses(m).get(1).hours(), "1234 BCD 08:05 a 12:00, 5678 FGH 12:10 a 16:00"); eq("y no queda lo de a mano", dc.days(), "");
        cv = java.util.Arrays.asList(cv.get(0));
        dc = Dias.parse("2027-01-04|BCD,NRX@720@960|0|\n", "NRX|1\n", cv, o, Z); dc.read(cv, o, Z);
        eq("camion de la tarjeta y furgon a mano", dc.days(), "2027-01-04|1234 BCD@485@720,NRX@720@960|0|\n");
        eq("sacar y meter la tarjeta", Dias.parse("", "", java.util.Arrays.asList(new Card.Vehicle(ms(m.atTime(8, 0)), ms(m.atTime(9, 0)), "1234BCD"), new Card.Vehicle(ms(m.atTime(9, 30)), ms(m.atTime(12, 0)), "1234BCD")), o, Z).uses(m).get(0).hours(), "08:00 a 12:00");
        System.out.println("DiasTest: " + n + " comprobaciones");
    }
}
