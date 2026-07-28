package gnu.io;

public final class SerialPortEvent {
    public static final int DATA_AVAILABLE = 1;
    public static final int OUTPUT_BUFFER_EMPTY = 2;
    public static final int CTS = 3;
    public static final int DSR = 4;
    public static final int RI = 5;
    public static final int CD = 6;
    public static final int OE = 7;
    public static final int PE = 8;
    public static final int FE = 9;
    public static final int BI = 10;

    private final SerialPort port;
    private final int eventType;
    private final boolean oldValue;
    private final boolean newValue;

    public SerialPortEvent(SerialPort port, int eventType, boolean oldValue, boolean newValue) {
        this.port = port;
        this.eventType = eventType;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    public SerialPort getSerialPort() {
        return port;
    }

    public int getEventType() {
        return eventType;
    }

    public boolean getOldValue() {
        return oldValue;
    }

    public boolean getNewValue() {
        return newValue;
    }
}
