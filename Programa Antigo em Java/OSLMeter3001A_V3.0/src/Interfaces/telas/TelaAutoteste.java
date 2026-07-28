// *****************************************
/*  
 *   RADinstruments LTDA - LMRI/DEN/UFPE
 *       Sistema OSL Automático V3.0
 *         (C)2025 Charles Nilton
 *      Data: 17/07/2025, hora: 14:27
 */
// *****************************************
package Interfaces.telas;

import com.jtattoo.plaf.graphite.GraphiteLookAndFeel;
import gnu.io.CommPortIdentifier;
import gnu.io.SerialPort;
import gnu.io.SerialPortEvent;
import gnu.io.SerialPortEventListener;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Properties;
import java.util.Timer;
import java.util.TimerTask;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.UIManager;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.BoxLayout;
import java.awt.Font;

public class TelaAutoteste extends javax.swing.JFrame implements Runnable, SerialPortEventListener {

    private int baudrate;
    private int timeout;
    private CommPortIdentifier cp;
    private SerialPort porta;
    private OutputStream saida;
    private InputStream entrada;
    private Thread threadLeitura;
    private boolean idPortaOk;
    private boolean portaOk;
    private boolean leitura;
    private boolean escrita;
    protected String palavraSerial = "";
    private String arquivoDeTexto = "";
    private JFileChooser fileChooser;
    private String stringSerial = "";
    private Timer threadBarraProgresso;
    private int flagBarraProgresso = 0;
    private String dados = "";
    private boolean flagConexao = false;
    private int contador;
    private int amostragem;
    private String nomePorta = "";
    private int contadorArquivo = 0;
    private String numeroArquivo[] = new String[4];
    private String parametrosComunicacaoTXT[] = new String[4];
    private String arquivoTXTComunicacao = "";

    public TelaAutoteste() {
        try {
            String caminhoAbsolutoImagem = "C:/OSLMeter3001A_V3.0/"
                    + "src/ImagensPNG/OSLmeter_32x29.png";
            setIconImage(new ImageIcon(caminhoAbsolutoImagem).getImage());
            initComponents();
            this.getRootPane().setDefaultButton(conectarEquipamento);
            barraProgresso.setStringPainted(true);
            fileChooser = new JFileChooser();

            identificarArqNum();
            identificarConexao();
            getPortaCOM();
            conectarEquipamento.requestFocus();
            contador = 1;
            amostragem = 100;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha na inicialização do Autoteste!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            System.exit(0);
        }
    }

    public void identificarArqNum() {
        FileReader arq;
        try {
            arq = new FileReader("C:/OSLMeter3001A_V3.0/"
                    + "config/arqNum.txt");
            BufferedReader lerArq = new BufferedReader(arq);
            String linha = "";
            int i = 0;
            do {
                linha = lerArq.readLine();
                if (linha != null) {
                    numeroArquivo[i] = linha;
                    //System.out.printf("%s\n", numeroArquivo[i]);
                    i++;
                }
            } while (linha != null);
            arq.close();
            contadorArquivo = Integer.parseInt(numeroArquivo[0]);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao identificar porta!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.CLOSED_OPTION);
        }
    }

    public void getPortaCOM() {
        java.util.List<String> list = new ArrayList<>();
        Enumeration thePorts = CommPortIdentifier.getPortIdentifiers();
        String opcao = "\r\n";

        if (thePorts.hasMoreElements()) {
            while (thePorts.hasMoreElements()) {

                CommPortIdentifier com = (CommPortIdentifier) thePorts.nextElement();
                switch (com.getPortType()) {
                    case CommPortIdentifier.PORT_SERIAL:
                        list.add(com.getName());
                    //portaCOM.setSelectedItem(com.getName());
                    //nomePorta = com.getName();
                }
            }
            // identificar as portas Seriais disponiveis
            // ------------------------------------
            for (String s : list) {
                opcao = opcao + s + " ";
            }
            if (list.size() > 1) {
                nomePorta = JOptionPane.showInputDialog(null, "Please select a serial port: " + opcao);
            } else {
                nomePorta = list.get(0);
            }
            // ------------------------------------
        }
    }

    // verificar conexao do sistema OSL
    public void identificarConexao() {
        FileReader arq;
        try {
            arq = new FileReader("C:/OSLMeter3001A_V3.0/"
                    + "serial/comunicacao.txt");
            BufferedReader lerArq = new BufferedReader(arq);
            String linha = "";
            int i = 0;
            do {
                linha = lerArq.readLine();
                if (linha != null) {
                    parametrosComunicacaoTXT[i] = linha;
                    //System.out.printf("%s\n", parametrosComunicacaoTXT[i]);
                    i++;
                }
            } while (linha != null);
            arq.close();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, new JLabel("Failed to identify port!", JLabel.CENTER),
                    "System Message", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public void escreverArquivoComunicacao() {
        arquivoTXTComunicacao += parametrosComunicacaoTXT[0] + "\r\n"; // serial port
        arquivoTXTComunicacao += parametrosComunicacaoTXT[1] + "\r\n"; // baud rate
        if (flagConexao == true) {
            arquivoTXTComunicacao += "conectado" + "\r\n";
        } else {
            arquivoTXTComunicacao += "desconectado" + "\r\n";
        }
        try {
            // salvar arquivo auxiliar 
            String caminhoAbsolutoArqSerial = "C:/OSLMeter3001A_V3.0/serial/comunicacao.txt";
            File file = new File(caminhoAbsolutoArqSerial);
            if (!file.exists()) {
                file.createNewFile();
            }
            FileWriter writer = new FileWriter(file);
            writer.write(arquivoTXTComunicacao);
            writer.flush();
            writer.close();

            arquivoTXTComunicacao = "";
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, new JLabel("Failed to save communication parameters! Verify connection and try again.", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public void setPalavra(String dados) {
        palavraSerial = dados;
    }

    public String getPalavra() {
        return palavraSerial;
    }

    public void habilitarEscrita() {
        escrita = true;
        leitura = false;
    }

    public void habilitarLeitura() {
        escrita = false;
        leitura = true;
    }

    public void obterIdDaPorta() {
        try {
            // cp = CommPortIdentifier.getPortIdentifier(portaCOM.getSelectedItem().toString());
            cp = CommPortIdentifier.getPortIdentifier(nomePorta);
            if (cp == null) {
                //System.out.println("Falha na porta");
                idPortaOk = false;
            }
            idPortaOk = true;
        } catch (Exception e) {
            //System.out.println("Falha no ID da porta");
            idPortaOk = false;
        }
    }

    public void abrirPorta() {
        try {
            porta = (SerialPort) cp.open("SerialComLeitura", timeout);
            portaOk = true;
            //configurar parâmetros
            porta.setSerialPortParams(baudrate,
                    porta.DATABITS_8,
                    porta.STOPBITS_1,
                    porta.PARITY_NONE);
            porta.setFlowControlMode(SerialPort.FLOWCONTROL_NONE);
        } catch (Exception e) {
            portaOk = false;
            JOptionPane.showMessageDialog(null, new JLabel("Failed to connect to OSLMeter!", JLabel.CENTER),
                    "System Message", JOptionPane.PLAIN_MESSAGE);

            JOptionPane.showMessageDialog(null, "  The serial port can be found in:\n  "
                    + "(1) Control Panel;\n  "
                    + "(2) System;\n  "
                    + "(3) Device Manager;\n  "
                    + "(4) Ports (COM & LPT);\n  "
                    + "(5) Serial Device (COM" + nomePorta + " ?).",
                    "System Message", JOptionPane.CLOSED_OPTION);
            System.exit(0);
        }
    }

    public void lerDados() {
        if (escrita == false) {
            try {
                entrada = porta.getInputStream();
            } catch (Exception e) {
                System.out.println("Falha no fluxo de dados");
            }
            try {
                porta.addEventListener(this);

            } catch (Exception e) {
                //System.out.println("Falha ao receber dados");
            }
            porta.notifyOnDataAvailable(true);
            try {
                threadLeitura = new Thread(this);
                threadLeitura.start();
                run();

            } catch (Exception e) {
                System.out.println("Falha na thread serial");
            }
        }
    }

    public void enviarUmaString(String msg) {
        if (escrita == true) {
            try {
                saida = porta.getOutputStream();
                saida.write(msg.getBytes());
                Thread.sleep(100);
                saida.flush();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, new JLabel("Falha na comunicação com OSLMeter!", JLabel.CENTER),
                        "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(null, "  To locate the communication port:\n  (1) Open Control Panel;\n  (2) Access System settings;\n"
                    + "  (3) Go to Device Manager;\n  (4) Expand Ports (COM & LPT);\n  (5) Look for USB Serial Device (COMX).",
                    "System Notification", JOptionPane.INFORMATION_MESSAGE);
            System.exit(0);
        }
    }

    public void run() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            System.out.println("Falha na thread serial");
        }
    }

    public void serialEvent(SerialPortEvent ev) {
        StringBuffer bufferLeitura = new StringBuffer();
        int novoDado = 0;

        switch (ev.getEventType()) {
            case SerialPortEvent.BI:
            case SerialPortEvent.OE:
            case SerialPortEvent.FE:
            case SerialPortEvent.PE:
            case SerialPortEvent.CD:
            case SerialPortEvent.CTS:
            case SerialPortEvent.DSR:
            case SerialPortEvent.RI:
            case SerialPortEvent.OUTPUT_BUFFER_EMPTY:
                break;
            case SerialPortEvent.DATA_AVAILABLE:
                while (novoDado != -1) {
                    try {
                        novoDado = entrada.read();
                        if (novoDado == -1) {
                            break;
                        }
                        if ('\r' == (char) novoDado) {
                            bufferLeitura.append(' ');
                        } else {
                            bufferLeitura.append((char) novoDado);
                        }
                    } catch (IOException ioe) {
                        System.out.println("Falha na leitura serial");
                    }
                }
                setPalavra(new String(bufferLeitura));
                //System.out.println(getPalavra());

                processarDados();
                break;
        }
    }

    public void processarDados() {
        // mascara em ingles
        DecimalFormat df = new DecimalFormat("###,###,##0.00");
        df.setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(Locale.ENGLISH));

        String integralLuzRefAUX = "";
        String correnteLEDLeituraAUX = "";
        String correnteLEDZeramentoAUX = "";
        String tensaoPMTRefAUX = "";
        String statusMotoresfAUX = "";

        // 0 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20 21 22 23 24 25 26 27 28 29 30 31 32 33 34 35 36 37 38 39 40 41 42 43 44 45 46 47 48 49 50 51 52 53 54 55 56 57 58 59 60 61 62 63 64
        // # L 1 % L 0 0 1 2 0  4  1  &  #  L  1  %  E  0  0  0  0  8  9  0  &  #  L  1  %  F  0  0  0  0  9  3  8  &  #  L  1  %  V  0  0  0  1  0  3  9  &  #  L  1  %  M  0  0  0  1  0  1  0  &
        try {
            dados = getPalavra();

            if (!dados.substring(4, 5).equals("I") && !dados.substring(4, 5).equals("R")) {
                //System.out.println(dados);                        // verificar palavra completa

                integralLuzRefAUX = dados.substring(5, 12);         // integral 3 seg luz ref
                correnteLEDLeituraAUX = dados.substring(18, 25);    // corrente LED max 200 mmA
                correnteLEDZeramentoAUX = dados.substring(31, 38);  // corrente LED max 900 mmA
                tensaoPMTRefAUX = dados.substring(44, 51);          // tensao de Vref 1,1V max
                statusMotoresfAUX = dados.substring(57, 64);        // status sobre os motores

                IntegralLuzReferencia.setText("" + Integer.parseInt(integralLuzRefAUX));
                correnteLEDLeitura.setText("" + Integer.parseInt(correnteLEDLeituraAUX));
                correnteLEDZeramento.setText("" + Integer.parseInt(correnteLEDZeramentoAUX));
                tensaoReferenciaPMT.setText("" + Integer.parseInt(tensaoPMTRefAUX));

                mostrarResultadoAutoteste(integralLuzRefAUX, correnteLEDLeituraAUX, correnteLEDZeramentoAUX, tensaoPMTRefAUX, statusMotoresfAUX);
                iniciarAutoteste.setEnabled(true);

            } else {
                iniciarAutoteste.setEnabled(true);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Self-test failed!", JLabel.CENTER),
                    "System Message", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public static void mostrarResultadoAutoteste(String luzReferencia, String correnteLedLeitura,
            String correnteLedZeramento, String tensaoPMT, String statusMotores) {
        // 0000000 - motores ok; 
        // 0000001 - motor torre travado; 
        // 0000010 - motor pista travado; 
        // 0000100 - motor leitura travado
        String statusMotoresAUX = "";
        if (statusMotores.equals("0000000")) {
            statusMotoresAUX = "Motors OK";
        } else if (statusMotores.equals("0000001")) {
            statusMotoresAUX = "Tower motor jammed!";
        } else if (statusMotores.equals("0000010")) {
            statusMotoresAUX = "Track motor jammed!";
        } else if (statusMotores.equals("0000100")) {
            statusMotoresAUX = "Reading motor jammed!";
        }

        JPanel painel = new JPanel();
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));

        JLabel linha1 = new JLabel("Reference Light: " + Integer.parseInt(luzReferencia) + " counts", JLabel.CENTER);
        JLabel linha2 = new JLabel("PMT Reference Voltage: " + Integer.parseInt(tensaoPMT) + " mV", JLabel.CENTER);
        JLabel linha3 = new JLabel("Reading LED Current: " + Integer.parseInt(correnteLedLeitura) + " mA", JLabel.CENTER);
        JLabel linha4 = new JLabel("Zeroing LED Current: " + Integer.parseInt(correnteLedZeramento) + " mA", JLabel.CENTER);
        JLabel linha5 = new JLabel("Motor Status: " + statusMotoresAUX, JLabel.CENTER);

        // Fonte padrão
        Font fonte = new Font("Arial", Font.PLAIN, 14);
        linha1.setFont(fonte);
        linha2.setFont(fonte);
        linha3.setFont(fonte);
        linha4.setFont(fonte);
        linha5.setFont(fonte);

        painel.add(linha1);
        painel.add(linha2);
        painel.add(linha3);
        painel.add(linha4);
        painel.add(linha5);

        JOptionPane.showMessageDialog(null, painel, "Self-test Results", JOptionPane.INFORMATION_MESSAGE);
    }

    public void fecharCom() {
        try {
            porta.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao fechar porta serial!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public String obterPorta() {
        return portaCOM.getSelectedItem().toString();
    }

    public int obterBaudrate() {
        return baudrate;
    }

    public void atualizarBarraProgresso() {
        int delay = 0;   // sem delay 
        int tempo = 450; // 450 x 100 = 45000 ou 45 seg(tempo fixo) 
        threadBarraProgresso = new Timer();
        threadBarraProgresso.scheduleAtFixedRate(new TimerTask() {
            int i = 0;

            public void run() {
                flagBarraProgresso = 1;
                barraProgresso.setValue(i);
                if (i == 100) {
                    threadBarraProgresso.cancel();
                    flagConexao = false;
                    //escreverArquivo(); // salvar porta de comunicacao COMX
                    desconectarEquipamento();
                }
                i++;
            }
        }, delay, tempo);
    }

    void delay_ms(int tempo) {
        try {
            Thread.sleep(tempo);
        } catch (InterruptedException ex) {
            System.out.println("Falha na thread delay");
        }
    }

    public void desconectarEquipamento() {
        //fecharCom();
        //conectarEquipamento.setEnabled(true);
        //desconectarEquipamento.setEnabled(false);
        //iniciarAutoteste.setEnabled(false);
        //portaCOM.setEnabled(true);
        //velocidadeCOM.setEnabled(true);
        //barraProgresso.setValue(0);
        if (flagBarraProgresso == 1) {
            threadBarraProgresso.cancel();
            flagBarraProgresso = 0;
        }

//        JOptionPane.showMessageDialog(null, new JLabel("OSLMeter desconectado!", JLabel.CENTER),
//                "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
    }

    public void escreverArquivo() {
        arquivoDeTexto += portaCOM.getSelectedItem() + "\r\n";
        arquivoDeTexto += velocidadeCOM.getSelectedItem() + "\r\n";
        if (flagConexao == true) {
            arquivoDeTexto += "conectado" + "\r\n";
        } else {
            arquivoDeTexto += "desconectado" + "\r\n";
        }
        try {
            // salva arquivo auxiliar sistema
            String caminhoAbsolutoArqSerial = "C:/OSLMeter3001A_V3.0/"
                    + "serial/comunicacao.txt";
            File file = new File(caminhoAbsolutoArqSerial);
            if (!file.exists()) {
                file.createNewFile();
            }
            FileWriter writer = new FileWriter(file);
            writer.write(arquivoDeTexto);
            writer.flush();
            writer.close();
            arquivoDeTexto = "";
            iniciarAutoteste.setEnabled(false);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao gravar parâmetros de comunicação!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel4 = new javax.swing.JPanel();
        jLabel8 = new javax.swing.JLabel();
        portaCOM = new javax.swing.JComboBox();
        jLabel9 = new javax.swing.JLabel();
        velocidadeCOM = new javax.swing.JComboBox();
        conectarEquipamento = new javax.swing.JButton();
        desconectarEquipamento = new javax.swing.JButton();
        jPanel1 = new javax.swing.JPanel();
        jLabel10 = new javax.swing.JLabel();
        IntegralLuzReferencia = new javax.swing.JTextField();
        jLabel11 = new javax.swing.JLabel();
        tensaoReferenciaPMT = new javax.swing.JTextField();
        correnteLEDLeitura = new javax.swing.JTextField();
        jLabel12 = new javax.swing.JLabel();
        correnteLEDZeramento = new javax.swing.JTextField();
        jLabel13 = new javax.swing.JLabel();
        jPanel3 = new javax.swing.JPanel();
        barraProgresso = new javax.swing.JProgressBar();
        iniciarAutoteste = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Self-Test");
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
        });

        jPanel4.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        jLabel8.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel8.setText("COM Port (usb):");

        portaCOM.setEditable(true);
        portaCOM.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        portaCOM.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9", "COM10", "COM11", "COM12", "COM13", "COM14", "COM15", "COM16", "COM17", "COM18", "COM19", "COM20", "COM21", "COM22", "COM23", "COM24", "COM25", "COM54", " ", " " }));
        portaCOM.setSelectedIndex(25);
        portaCOM.setToolTipText("Serial Port ");
        portaCOM.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));

        jLabel9.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel9.setText("Baud Rate (bps):");

        velocidadeCOM.setEditable(true);
        velocidadeCOM.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        velocidadeCOM.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "1200", "2400", "4800", "9600", "14400", "19200", "38400", "56000", "57600", "115200" }));
        velocidadeCOM.setSelectedIndex(9);
        velocidadeCOM.setToolTipText("Data Speed");
        velocidadeCOM.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));

        conectarEquipamento.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        conectarEquipamento.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/conectado_30x30.png"))); // NOI18N
        conectarEquipamento.setText("Connect");
        conectarEquipamento.setToolTipText("Connect System");
        conectarEquipamento.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        conectarEquipamento.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        conectarEquipamento.setMaximumSize(new java.awt.Dimension(129, 41));
        conectarEquipamento.setMinimumSize(new java.awt.Dimension(129, 41));
        conectarEquipamento.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                conectarEquipamentoActionPerformed(evt);
            }
        });

        desconectarEquipamento.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        desconectarEquipamento.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/desconectado_30x30.png"))); // NOI18N
        desconectarEquipamento.setText("Disconnect");
        desconectarEquipamento.setToolTipText("Disconnect System");
        desconectarEquipamento.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        desconectarEquipamento.setEnabled(false);
        desconectarEquipamento.setHideActionText(true);
        desconectarEquipamento.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        desconectarEquipamento.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                desconectarEquipamentoActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addGap(21, 21, 21)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel8, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel9, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(velocidadeCOM, javax.swing.GroupLayout.PREFERRED_SIZE, 79, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(portaCOM, 0, 1, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(conectarEquipamento, javax.swing.GroupLayout.PREFERRED_SIZE, 127, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(desconectarEquipamento)
                .addGap(21, 21, 21))
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addGap(22, 22, 22)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(portaCOM, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel8))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(velocidadeCOM, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel9)))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addGap(30, 30, 30)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(conectarEquipamento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(desconectarEquipamento))))
                .addContainerGap(21, Short.MAX_VALUE))
        );

        jPanel1.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        jLabel10.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel10.setText("Eraser ILED (mA):");

        IntegralLuzReferencia.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        IntegralLuzReferencia.setText("0");
        IntegralLuzReferencia.setToolTipText("~ 12000 Integral");

        jLabel11.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel11.setText("Ref. Voltage PMT (V):");

        tensaoReferenciaPMT.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tensaoReferenciaPMT.setText("0");
        tensaoReferenciaPMT.setToolTipText("Vref ~ 1034 mV");

        correnteLEDLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        correnteLEDLeitura.setText("0");
        correnteLEDLeitura.setToolTipText("Current ~900 mA");

        jLabel12.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel12.setText("Reader ILED (mA):");

        correnteLEDZeramento.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        correnteLEDZeramento.setText("0");
        correnteLEDZeramento.setToolTipText("Current ~900 mA");

        jLabel13.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel13.setText("Ref. Light Source  (3s):");

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(45, 45, 45)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel13, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel12, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(correnteLEDLeitura, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(IntegralLuzReferencia, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(59, 59, 59)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel10, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel11, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(tensaoReferenciaPMT, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(correnteLEDZeramento, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(67, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(22, 22, 22)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel11, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(IntegralLuzReferencia, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jLabel13, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(tensaoReferenciaPMT, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER, false)
                    .addComponent(correnteLEDLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel12, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel10, javax.swing.GroupLayout.PREFERRED_SIZE, 20, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(correnteLEDZeramento, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(17, 17, 17))
        );

        jPanel3.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        barraProgresso.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        barraProgresso.setToolTipText("Diagnostic Test ...");

        iniciarAutoteste.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        iniciarAutoteste.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/enviar_28x28.png"))); // NOI18N
        iniciarAutoteste.setText("Start");
        iniciarAutoteste.setToolTipText("Start Self-Test");
        iniciarAutoteste.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        iniciarAutoteste.setEnabled(false);
        iniciarAutoteste.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        iniciarAutoteste.setMaximumSize(new java.awt.Dimension(129, 41));
        iniciarAutoteste.setMinimumSize(new java.awt.Dimension(129, 41));
        iniciarAutoteste.setPreferredSize(new java.awt.Dimension(129, 41));
        iniciarAutoteste.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                iniciarAutotesteActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(barraProgresso, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(18, 18, 18)
                .addComponent(iniciarAutoteste, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(iniciarAutoteste, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(barraProgresso, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel4, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        setSize(new java.awt.Dimension(578, 338));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void conectarEquipamentoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_conectarEquipamentoActionPerformed
        identificarConexao();
        if (parametrosComunicacaoTXT[2].equals("desconectado")) {
            flagConexao = true;
            getPortaCOM();
            escreverArquivoComunicacao(); // salvar porta de comunicacao COMX
            baudrate = Integer.parseInt(this.velocidadeCOM.getSelectedItem().toString());
            obterIdDaPorta();
            abrirPorta();
            habilitarLeitura();
            lerDados();
            conectarEquipamento.setEnabled(false);
            desconectarEquipamento.setEnabled(true);
            iniciarAutoteste.setEnabled(false);
            portaCOM.setEnabled(false);
            velocidadeCOM.setEnabled(false);
            tensaoReferenciaPMT.setText("0");
            correnteLEDLeitura.setText("0");
            IntegralLuzReferencia.setText("0");
            correnteLEDZeramento.setText("0");

            // enviar paramentros de autoteste
            habilitarEscrita();
            delay_ms(1000);
            // #S1%M1G3L03000P4Z03000Q4&
            enviarUmaString("#S1%M1G3L03000P4Z03000Q4&"); // condicao fixa para Autoteste
            delay_ms(100);

            JOptionPane.showMessageDialog(null, new JLabel("OSLMeter conectado!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);

        } else if (parametrosComunicacaoTXT[2].equals("conectado")) {
            JOptionPane.showMessageDialog(null, new JLabel("Desconectar na tela de Leitura para realizar autoteste!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            this.dispose();
        }
    }//GEN-LAST:event_conectarEquipamentoActionPerformed

    private void desconectarEquipamentoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_desconectarEquipamentoActionPerformed
        identificarConexao();
        if (parametrosComunicacaoTXT[2].equals("conectado")) {
            flagConexao = false;
            escreverArquivoComunicacao(); // salvar porta de comunicacao COMX
            fecharCom();
            conectarEquipamento.setEnabled(true);
            desconectarEquipamento.setEnabled(false);
            iniciarAutoteste.setEnabled(false);
            portaCOM.setEnabled(true);
            velocidadeCOM.setEnabled(true);
            tensaoReferenciaPMT.setText("0");
            correnteLEDLeitura.setText("0");
            IntegralLuzReferencia.setText("0");
            correnteLEDZeramento.setText("0");
            barraProgresso.setValue(0);

            if (flagBarraProgresso == 1) {
                threadBarraProgresso.cancel();
                flagBarraProgresso = 0;
            }

            JOptionPane.showMessageDialog(null, new JLabel("OSLMeter desconectado!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }//GEN-LAST:event_desconectarEquipamentoActionPerformed

    private void iniciarAutotesteActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_iniciarAutotesteActionPerformed
        iniciarAutoteste.setEnabled(false);
        habilitarEscrita();
        delay_ms(1000);
        enviarUmaString("#S1%C0011&");
        delay_ms(100);

        if (flagBarraProgresso == 0) {
            barraProgresso.setValue(0);
            atualizarBarraProgresso();
        }
    }//GEN-LAST:event_iniciarAutotesteActionPerformed

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        identificarConexao();
        if (parametrosComunicacaoTXT[2].equals("conectado")) {
            flagConexao = false;
            escreverArquivoComunicacao(); // salvar porta de comunicacao COMX
            fecharCom();
            conectarEquipamento.setEnabled(true);
            desconectarEquipamento.setEnabled(false);
            iniciarAutoteste.setEnabled(false);
            portaCOM.setEnabled(true);
            velocidadeCOM.setEnabled(true);
            tensaoReferenciaPMT.setText("0");
            correnteLEDLeitura.setText("0");
            IntegralLuzReferencia.setText("0");
            correnteLEDZeramento.setText("0");
            barraProgresso.setValue(0);

            if (flagBarraProgresso == 1) {
                threadBarraProgresso.cancel();
                flagBarraProgresso = 0;
            }
        }
    }//GEN-LAST:event_formWindowClosed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException ex) {
            java.util.logging.Logger.getLogger(TelaAutoteste.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(TelaAutoteste.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(TelaAutoteste.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(TelaAutoteste.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new TelaAutoteste().setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTextField IntegralLuzReferencia;
    private javax.swing.JProgressBar barraProgresso;
    private javax.swing.JButton conectarEquipamento;
    private javax.swing.JTextField correnteLEDLeitura;
    private javax.swing.JTextField correnteLEDZeramento;
    private javax.swing.JButton desconectarEquipamento;
    private javax.swing.JButton iniciarAutoteste;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JComboBox portaCOM;
    private javax.swing.JTextField tensaoReferenciaPMT;
    private javax.swing.JComboBox velocidadeCOM;
    // End of variables declaration//GEN-END:variables
}
