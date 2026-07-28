package gnu.io;

final class SerialPortAdapter extends CommPort {
    private final SerialPort serialPort;

    SerialPortAdapter(com.fazecast.jSerialComm.SerialPort nativePort, String name) {
        serialPort = new SerialPort(nativePort, name);
        serialPort.open();
    }

    @Override
    public String getName() {
        return serialPort.getName();
    }

    @Override
    public java.io.InputStream getInputStream() throws java.io.IOException {
        return serialPort.getInputStream();
    }

    @Override
    public java.io.OutputStream getOutputStream() throws java.io.IOException {
        return serialPort.getOutputStream();
    }

    @Override
    public void close() {
        serialPort.close();
    }
}
