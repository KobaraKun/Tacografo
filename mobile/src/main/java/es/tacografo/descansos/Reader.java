package es.tacografo.descansos;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import java.io.IOException;
import java.util.Arrays;

/** Lector de tarjetas conectado al movil por USB. */
final class Reader {
    private static final String PERMISSION = "es.tacografo.descansos.USB";

    static UsbInterface ccid(UsbDevice d) {
        for (int i = 0; i < d.getInterfaceCount(); i++)
            if (d.getInterface(i).getInterfaceClass() == UsbConstants.USB_CLASS_CSCID) return d.getInterface(i);
        return null;
    }

    static UsbDevice find(Context c) {
        for (UsbDevice d : c.getSystemService(UsbManager.class).getDeviceList().values()) if (ccid(d) != null) return d;
        return null;
    }

    static void withPermission(Context c, UsbDevice d, Runnable yes, Runnable no) {
        UsbManager um = c.getSystemService(UsbManager.class);
        if (um.hasPermission(d)) { yes.run(); return; }
        Context app = c.getApplicationContext();
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                app.unregisterReceiver(this);
                if (um.hasPermission(d)) yes.run(); else no.run();
            }
        };
        IntentFilter f = new IntentFilter(PERMISSION);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(r, f);
        um.requestPermission(d, PendingIntent.getBroadcast(app, 0, new Intent(PERMISSION).setPackage(app.getPackageName()),
                Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
    }

    /** Bloquea: llamar fuera del hilo principal. */
    static Card.Result read(Context c, UsbDevice d, Card.Progress p) throws IOException {
        UsbInterface itf = ccid(d);
        UsbEndpoint in = null, out = null;
        for (int i = 0; i < itf.getEndpointCount(); i++) {
            UsbEndpoint e = itf.getEndpoint(i);
            if (e.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
            if (e.getDirection() == UsbConstants.USB_DIR_IN) in = e; else out = e;
        }
        UsbDeviceConnection con = c.getSystemService(UsbManager.class).openDevice(d);
        if (con == null || in == null || out == null) {
            if (con != null) con.close();
            throw new IOException("No se puede abrir el lector. Desconéctalo y vuelve a conectarlo");
        }
        final UsbEndpoint fin = in, fout = out;
        try {
            if (!con.claimInterface(itf, true)) throw new IOException("Otra app está usando el lector");
            Ccid ccid = new Ccid(new Ccid.Pipe() {
                @Override public void write(byte[] b) throws IOException {
                    if (con.bulkTransfer(fout, b, b.length, 5000) != b.length) throw new IOException("Se ha perdido la conexión con el lector");
                }
                @Override public byte[] read(int ms) throws IOException {
                    byte[] b = new byte[fin.getMaxPacketSize()];
                    int n = con.bulkTransfer(fin, b, b.length, ms);
                    if (n < 0) throw new IOException("Se ha perdido la conexión con el lector");
                    return Arrays.copyOf(b, n);
                }
            }, Ccid.features(con.getRawDescriptors()));
            ccid.powerOn();
            Card.Result r = new Card(ccid::apdu).readAll(System.currentTimeMillis(), p);
            try { ccid.powerOff(); } catch (IOException ignored) { }
            return r;
        } finally {
            con.releaseInterface(itf);
            con.close();
        }
    }

    private Reader() { }
}
