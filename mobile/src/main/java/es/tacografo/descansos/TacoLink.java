package es.tacografo.descansos;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.os.SystemClock;
import java.util.UUID;

/** El Bluetooth de la prueba con el tacografo. Apunta cada paso con su tiempo, que es lo que hace falta para saber donde falla. */
@SuppressLint("MissingPermission")
@SuppressWarnings("deprecation")
final class TacoLink {
    static final int SEARCH = 0, FOUND = 1, PAIR = 2, OPEN = 3, READ = 4, DONE = 5, FAILED = 6;

    interface Watcher { void step(int step, String detail); }

    private static final UUID SERVICE = UUID.fromString("fa213def-aef4-475c-bcea-0a8d69073efc"), DOWNLOAD = UUID.fromString("eef90782-55dd-4388-b80b-695aba7a69b5"),
            FIFO = UUID.fromString("e413960c-75ba-4ca9-8a67-99bc052a1b13"), CREDITS = UUID.fromString("e168d1a6-304f-42b4-ab96-4cd1d4efebd9"),
            CONFIG = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private final Context c; private final Watcher w;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final StringBuilder log = new StringBuilder();
    private final long t0 = SystemClock.elapsedRealtime();
    private BluetoothLeScanner scanner;
    private BluetoothDevice device;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic fifo, credits;
    private boolean bonding, over, sent, wasBonded, linked;
    private long since, bonded;
    private int step = SEARCH, tries;
    Taco.Session session;

    TacoLink(Context c, Watcher w) { this.c = c.getApplicationContext(); this.w = w; }

    static BluetoothAdapter adapter(Context c) {
        BluetoothManager m = c.getSystemService(BluetoothManager.class);
        return m == null ? null : m.getAdapter();
    }

    String log() { return log.toString(); }
    /** El tacografo ya estaba vinculado de antes. */
    boolean known() { return wasBonded; }

    private void note(String s) { log.append(String.format(java.util.Locale.ROOT, "%6d ms  ", SystemClock.elapsedRealtime() - t0)).append(s).append('\n'); }

    private void to(int s, String detail) { step = s; if (!over) w.step(s, detail); }

    void start() {
        c.registerReceiver(bonds, new IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED));
        scanner = adapter(c).getBluetoothLeScanner();
        if (scanner == null) { fail("El Bluetooth está apagado."); return; }
        note("Android " + android.os.Build.VERSION.RELEASE + ", " + android.os.Build.MODEL + ", app 1." + Update.current(c));
        note("busca");
        to(SEARCH, null);
        scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scan);
        h.postDelayed(lost, 30_000);
    }

    private final Runnable lost = () -> fail("No encuentro ningún tacógrafo cerca. Mira que en el tacógrafo ponga que espera la conexión.");
    private final Runnable late = () -> fail(step == PAIR ? "No se ha completado la vinculación." : "El tacógrafo no contesta.");

    private final ScanCallback scan = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) {
            String n = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName();
            java.util.List<ParcelUuid> u = r.getScanRecord() == null ? null : r.getScanRecord().getServiceUuids();
            boolean named = n != null && n.toUpperCase(java.util.Locale.ROOT).startsWith("DTCO"),
                    served = u != null && (u.contains(new ParcelUuid(SERVICE)) || u.contains(new ParcelUuid(DOWNLOAD)));
            if (device != null || over || !named && !served) return;
            device = r.getDevice();
            wasBonded = device.getBondState() == BluetoothDevice.BOND_BONDED;
            h.removeCallbacks(lost);
            scanner.stopScan(this);
            note("encontrado, señal " + r.getRssi() + (wasBonded ? ", ya vinculado" : ", sin vincular") + (served ? ", anuncia el servicio" : ""));
            to(FOUND, n);
            h.postDelayed(late, 20_000);
            gatt = device.connectGatt(c, false, calls, BluetoothDevice.TRANSPORT_LE);
        }
        @Override public void onScanFailed(int e) { fail("Android no deja buscar por Bluetooth (" + e + ")."); }
    };

    private final BroadcastReceiver bonds = new BroadcastReceiver() {
        @Override public void onReceive(Context x, Intent i) {
            BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (device == null || d == null || !d.getAddress().equals(device.getAddress())) return;
            int s = i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, 0);
            note("vinculo " + (s == BluetoothDevice.BOND_BONDING ? "en marcha" : s == BluetoothDevice.BOND_BONDED ? "hecho" : "no, motivo " + i.getIntExtra("android.bluetooth.device.extra.REASON", -1)));
            bonding = s == BluetoothDevice.BOND_BONDING;
            if (bonding) { h.removeCallbacks(late); h.postDelayed(late, 90_000); to(PAIR, null); }
            else if (s == BluetoothDevice.BOND_BONDED) {
                bonded = SystemClock.elapsedRealtime();
                h.removeCallbacks(late);
                h.postDelayed(late, 20_000);
                to(OPEN, null);
                // Android suele repetir solo la orden que pidio el vinculo. Si no, se repite aqui.
                h.postDelayed(() -> { if (!over && !sent && credits != null) subscribe(credits); }, 250);
            } else if (!over) fail("La vinculación no se ha aceptado, o el tacógrafo la ha rechazado.");
        }
    };

    private void subscribe(BluetoothGattCharacteristic k) {
        BluetoothGattDescriptor d = k.getDescriptor(CONFIG);
        if (d == null) { fail("El tacógrafo no ofrece los avisos que hacen falta."); return; }
        gatt.setCharacteristicNotification(k, true);
        d.setValue(BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
        boolean ok = gatt.writeDescriptor(d);
        note("pide avisos de " + (k == credits ? "permisos" : "datos") + (ok ? "" : " (ocupado)"));
        if (!ok && ++tries < 12) h.postDelayed(() -> { if (!over && (k != credits || !sent)) subscribe(k); }, 60);
    }

    private void write(BluetoothGattCharacteristic k, byte[] v, int left) {
        if (over || gatt == null) return;
        k.setWriteType((k.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        k.setValue(v);
        if (gatt.writeCharacteristic(k)) note((k == credits ? "-> permisos " : "-> ") + Taco.hex(v));
        else if (left > 0) h.postDelayed(() -> write(k, v, left - 1), 20); // Android solo hace una cosa a la vez
        else note("no se pudo enviar " + Taco.hex(v));
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (over || session == null) return;
            session.tick(SystemClock.elapsedRealtime());
            if (session.closed) { fail(session.denied ? "El tacógrafo no ha querido abrir la conversación." : "El tacógrafo ha cerrado la conversación."); return; }
            h.postDelayed(this, 50);
        }
    };

    private final BluetoothGattCallback calls = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
            h.post(() -> {
                if (over) return;
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    linked = true;
                    since = SystemClock.elapsedRealtime();
                    note("conectado");
                    if (!g.discoverServices()) fail("Android no ha podido leer los servicios del tacógrafo.");
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    long now = SystemClock.elapsedRealtime();
                    note("cortado, código " + status);
                    fail(!linked ? "No se ha podido conectar (código " + status + ")." : "El tacógrafo ha cortado la conexión "
                            + String.format(new java.util.Locale("es"), "a los %.1f s de ", (now - (bonded > 0 ? bonded : since)) / 1000f) + (bonded > 0 ? "vincular." : "conectar."));
                }
            });
        }
        @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
            h.post(() -> {
                if (over) return;
                BluetoothGattService s = g.getService(SERVICE);
                note("servicios " + g.getServices().size() + ", código " + status + (s == null ? ", falta el de datos" : ""));
                if (s == null) { fail("Este tacógrafo no ofrece los datos a otras apps."); return; }
                fifo = s.getCharacteristic(FIFO);
                credits = s.getCharacteristic(CREDITS);
                if (fifo == null || credits == null) { fail("El tacógrafo ofrece los datos de otra forma."); return; }
                session = new Taco.Session(new Taco.Out() {
                    @Override public void credits(int n) { write(credits, new byte[]{(byte) n}, 25); }
                    @Override public void fifo(byte[] p) { write(fifo, p, 25); }
                    @Override public void done() { finish(); }
                }, 20);
                g.setCharacteristicNotification(fifo, true);
                subscribe(credits);
            });
        }
        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            h.post(() -> {
                if (over) return;
                boolean first = d.getCharacteristic().getUuid().equals(CREDITS);
                note("avisos de " + (first ? "permisos" : "datos") + ", código " + status);
                if (status != BluetoothGatt.GATT_SUCCESS) return; // falta vincular: se repite al acabar el vinculo, o vence el plazo
                if (first && !sent) {
                    // En cuanto se puede: si no, el tacografo da la conexion por fallida.
                    sent = true;
                    write(credits, new byte[]{1}, 40);
                    h.postDelayed(() -> { if (!over) subscribe(fifo); }, 30);
                } else if (!first) { h.removeCallbacks(tick); h.post(tick); }
            });
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic k) {
            byte[] v = k.getValue().clone();
            boolean permit = k.getUuid().equals(CREDITS);
            h.post(() -> {
                if (over || session == null) return;
                note((permit ? "<- permisos " : "<- ") + Taco.hex(v));
                long now = SystemClock.elapsedRealtime();
                if (!permit) { session.onFifo(v, now); return; }
                if (v.length == 0) return;
                session.onCredits(v[0] & 255, now);
                if (step < READ && session.open()) { h.removeCallbacks(late); h.postDelayed(late, 40_000); to(READ, null); }
            });
        }
    };

    private void finish() {
        note("leído todo");
        write(credits, new byte[]{(byte) 0xFF}, 25);
        long took = SystemClock.elapsedRealtime() - since;
        h.postDelayed(() -> { to(DONE, "" + took); stop(); }, 350);
    }

    private void fail(String s) {
        if (over) return;
        note("FALLO en el paso " + step + ": " + s);
        w.step(FAILED, s);
        stop();
    }

    void stop() {
        if (over) return;
        over = true;
        h.removeCallbacksAndMessages(null);
        try { if (scanner != null) scanner.stopScan(scan); } catch (RuntimeException ignored) { }
        try { c.unregisterReceiver(bonds); } catch (RuntimeException ignored) { }
        if (gatt != null) { gatt.disconnect(); gatt.close(); gatt = null; }
    }
}
