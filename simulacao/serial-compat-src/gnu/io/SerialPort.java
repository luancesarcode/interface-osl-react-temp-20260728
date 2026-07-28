package gnu.io;

import com.fazecast.jSerialComm.SerialPortInvalidPortException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class SerialPort extends CommPort {
    public static final int DATABITS_5 = 5;
    public static final int DATABITS_6 = 6;
    public static final int DATABITS_7 = 7;
    public static final int DATABITS_8 = 8;
    public static final int STOPBITS_1 = 1;
    public static final int STOPBITS_2 = 2;
    public static final int PARITY_NONE = 0;
    public static final int PARITY_ODD = 1;
    public static final int PARITY_EVEN = 2;
    public static final int FLOWCONTROL_NONE = 0;

    private final com.fazecast.jSerialComm.SerialPort nativePort;
    private final String name;
    private SerialPortEventListener listener;
    private boolean listenerRegistered;
    private volatile boolean polling;
    private Thread pollingThread;

    SerialPort(com.fazecast.jSerialComm.SerialPort nativePort, String name) {
        this.nativePort = nativePort;
        this.name = name;
        open();
    }

    public void setSerialPortParams(int baudRate, int dataBits, int stopBits, int parity) {
        nativePort.setComPortParameters(baudRate, dataBits, stopBits, parity == PARITY_NONE
                ? com.fazecast.jSerialComm.SerialPort.NO_PARITY
                : parity == PARITY_ODD ? com.fazecast.jSerialComm.SerialPort.ODD_PARITY
                : com.fazecast.jSerialComm.SerialPort.EVEN_PARITY);
        nativePort.setComPortTimeouts(com.fazecast.jSerialComm.SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 100, 100);
    }

    public void setFlowControlMode(int mode) {
        nativePort.setFlowControl(0);
    }

    public void addEventListener(final gnu.io.SerialPortEventListener eventListener) {
        this.listener = eventListener;
    }

    public void notifyOnDataAvailable(boolean enabled) {
        if (!enabled || listenerRegistered || listener == null) {
            return;
        }
        listenerRegistered = true;
        polling = true;
        pollingThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (polling && nativePort.isOpen()) {
                    try {
                        if (nativePort.bytesAvailable() > 0) {
                            listener.serialEvent(new gnu.io.SerialPortEvent(SerialPort.this,
                                    gnu.io.SerialPortEvent.DATA_AVAILABLE, false, true));
                        } else {
                            Thread.sleep(10);
                        }
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }, "osl-serial-event-" + name);
        pollingThread.setDaemon(true);
        pollingThread.start();
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return new BurstInputStream(nativePort);
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        return nativePort.getOutputStream();
    }

    @Override
    public void close() {
        if (listenerRegistered) {
            polling = false;
            if (pollingThread != null) {
                pollingThread.interrupt();
            }
            listenerRegistered = false;
        }
        if (nativePort.isOpen()) {
            nativePort.closePort();
        }
    }

    void open() {
        if (!nativePort.openPort()) {
            throw new SerialPortInvalidPortException("Não foi possível abrir " + name, null);
        }
    }

    private static final class BurstInputStream extends InputStream {
        private final com.fazecast.jSerialComm.SerialPort nativePort;

        BurstInputStream(com.fazecast.jSerialComm.SerialPort nativePort) {
            this.nativePort = nativePort;
        }

        @Override
        public int read() throws IOException {
            byte[] one = new byte[1];
            if (nativePort.bytesAvailable() <= 0) {
                return -1;
            }
            int count = nativePort.readBytes(one, 1);
            return count <= 0 ? -1 : one[0] & 0xff;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int available = nativePort.bytesAvailable();
            if (available <= 0) {
                return -1;
            }
            int requested = Math.min(available, length);
            if (offset == 0) {
                return nativePort.readBytes(buffer, requested);
            }
            byte[] temporary = new byte[requested];
            int count = nativePort.readBytes(temporary, requested);
            if (count > 0) {
                System.arraycopy(temporary, 0, buffer, offset, count);
            }
            return count;
        }

        @Override
        public void close() throws IOException {
            // A chamada close() do stream legado não deve fechar a porta.
        }
    }
}
