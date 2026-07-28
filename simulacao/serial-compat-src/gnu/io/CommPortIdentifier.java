package gnu.io;

import com.fazecast.jSerialComm.SerialPort;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

public final class CommPortIdentifier {
    public static final int PORT_SERIAL = 1;

    private final String name;
    private final SerialPort nativePort;

    private CommPortIdentifier(SerialPort port) {
        this.name = port.getSystemPortName();
        this.nativePort = port;
    }

    public static Enumeration<CommPortIdentifier> getPortIdentifiers() {
        List<CommPortIdentifier> result = new ArrayList<CommPortIdentifier>();
        for (SerialPort port : SerialPort.getCommPorts()) {
            result.add(new CommPortIdentifier(port));
        }
        return Collections.enumeration(result);
    }

    public static CommPortIdentifier getPortIdentifier(String portName) {
        if (portName == null) {
            throw new IllegalArgumentException("Nome de porta nulo");
        }
        for (SerialPort port : SerialPort.getCommPorts()) {
            if (portName.equalsIgnoreCase(port.getSystemPortName())) {
                return new CommPortIdentifier(port);
            }
        }
        throw new IllegalArgumentException("Porta serial não encontrada: " + portName);
    }

    public int getPortType() {
        return PORT_SERIAL;
    }

    public String getName() {
        return name;
    }

    public String getCurrentOwner() {
        return nativePort.isOpen() ? "ocupada" : null;
    }

    public CommPort open(String owner, int timeout) {
        return new gnu.io.SerialPort(nativePort, name);
    }
}
