// *****************************************
/*  
 *   RADinstruments LTDA - LMRI/DEN/UFPE
 *       Sistema OSL Automático V3.0
 *         (C)2025 Charles Nilton
 *      Data: 28/07/2025, hora: 10:42
 */
// *****************************************
package Interfaces.telas;

import gnu.io.CommPortIdentifier;
import gnu.io.SerialPort;
import gnu.io.SerialPortEvent;
import gnu.io.SerialPortEventListener;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Enumeration;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public class TelaManutencao extends javax.swing.JFrame implements Runnable, SerialPortEventListener {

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
    private String dataSistema;
    private String stringSerial = "";
    private int contador;
    private int amostragem;
    private String parametrosComunicacaoTXT[] = new String[4];
    private String arquivoTXTComunicacao = "";
    private boolean flagConexao = false;
    private int contadorArquivo = 0;
    private String numeroArquivo[] = new String[4];
    private String nomePorta = "";
    private String formato = "dd/MM/yyyy HH:mm:ss";
    private double tempoDecorrido = 0.0;

    public TelaManutencao() {
        try {
            String caminhoAbsolutoImagem = "C:/OSLMeter3001A_V3.0/"
                    + "src/ImagensPNG/OSLmeter_32x29.png";
            setIconImage(new ImageIcon(caminhoAbsolutoImagem).getImage());
            initComponents();
            this.getRootPane().setDefaultButton(conectarLeitura);
            fileChooser = new JFileChooser();
            
            identificarArqNum();
            identificarConexao();
            getPortaCOM();
            conectarLeitura.requestFocus();
            contador = 1;
            amostragem = 100;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha na inicialização de manutenção!", JLabel.CENTER),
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
                nomePorta = JOptionPane.showInputDialog(null, "Escolha uma porta Serial: " + opcao);
            } else {
                nomePorta = list.get(0);
                portaCOM.setSelectedItem(list.get(0));
                //System.out.println(list.get(0));
            }
            // ------------------------------------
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
            JOptionPane.showMessageDialog(null, new JLabel("Falha na conexão com OSLMeter!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            JOptionPane.showMessageDialog(null, "  A porta Serial pode ser vista em:\n  "
                    + "(1) Painel de Controle;\n  "
                    + "(2) Sistema;\n  "
                    + "(3) Gerenciador de Dispositivos;\n  "
                    + "(4) Portas (COM e LPT);\n  "
                    + "(5) Dispositivo Serial (COM" + nomePorta + " ?).",
                    "Mensagem do sistema", JOptionPane.CLOSED_OPTION);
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
                //System.out.println("Falha na thread serial");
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
            JOptionPane.showMessageDialog(null, new JLabel("Erro no envio de comando serial!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            System.exit(0);
        }
    }

    public void run() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            //System.out.println("Falha na thread serial");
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
                        dadosTempoReal((char) novoDado);
                    } catch (IOException ioe) {
                        System.out.println("Falha na leitura serial");
                    }
                }
                setPalavra(new String(bufferLeitura));
                //recebeMensagem.append(getPalavra() + "\n");
                contador = 1;
                break;
        }
    }

    public void fecharCom() {
        try {
            porta.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Erro ao fechar porta: " + e.getMessage(), JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public String obterPorta() {
        return portaCOM.getSelectedItem().toString();
    }

    public int obterBaudrate() {
        return baudrate;
    }

    public void escreverArquivo(String caminhoDoArquivo) {
        String dataHora = new SimpleDateFormat(formato).format(new Date());
        try {
            PrintWriter saida = new PrintWriter(new FileWriter(caminhoDoArquivo + ".txt"));//".csv"

            saida.print("=================================================================" + "\r\n");
            saida.print("ARQUIVO DE LOG DE COMUNICAÇÃO SERIAL" + "\r\n");
            saida.print("=================================================================" + "\r\n");
            saida.print("Dispositivo/Sistema: LumiDeteck3001A" + "\r\n");
            saida.print("Gerado por         : RADinstruments Ltda" + "\r\n");
            saida.print("Caminho do Log     : " + caminhoDoArquivo + "\r\n");
            saida.print("=================================================================" + "\r\n");
            saida.print("Timestamp            | Tipo | Código    | Interpretação" + "\r\n");
            saida.print("---------------------------------------------------------------" + "\r\n");
            saida.print(arquivoDeTexto);

            arquivoDeTexto = "";
            saida.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao criar arquivo!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public void dadosTempoReal(char caracterDados) {
        String formatoDataHora = "dd/MM/yyyy HH:mm:ss";
        String dataHora = new SimpleDateFormat(formatoDataHora).format(new Date());

        stringSerial += caracterDados;

        if (stringSerial.length() == 13) {

            receberRX.append(stringSerial + "\r\n");
            receberRX.setCaretPosition(receberRX.getText().length());

            String tipo = stringSerial.substring(4, 5);
            String codigo = stringSerial.substring(5, 12);
            String interpretacao = "";

            if (tipo.equals("I")) {
                switch (codigo) {
                    case "0000000":
                        interpretacao = "Iniciar processo";
                        tempoDecorrido = 0.0; // Reinicia o tempo no início
                        break;
                    case "0000001":
                        interpretacao = "Motores na origem";
                        break;
                    case "0000010":
                        interpretacao = "Remover dosímetro";
                        break;
                    case "0000011":
                        interpretacao = "Ler código de barras";
                        break;
                    case "0000100":
                        interpretacao = "Verificar leitura do código de barras";
                        break;
                    case "0000101":
                        interpretacao = "Fim de leitura, avaliar descarte";
                        break;
                    case "0000110":
                        interpretacao = "Zerando dosímetro";
                        break;
                    case "0000111":
                        interpretacao = "Releitura dosímetro";
                        break;
                    case "0001000":
                        interpretacao = "Fim da releitura";
                        break;
                    case "0001001":
                        interpretacao = "Ejetando dosímetro da leitora";
                        break;
                    case "0001010":
                        interpretacao = "Dosímetro descartado";
                        break;
                    case "0001011":
                        interpretacao = "Aguardando nova recarga";
                        break;
                    case "0010000":
                        interpretacao = "Leitura Hp10 finalizada";
                        tempoDecorrido = 0.0; // Zera o tempo após leitura HP10
                        break;
                    case "0010001":
                        interpretacao = "Leitura Hp007 finalizada";
                        tempoDecorrido = 0.0; // Zera o tempo após leitura HP07
                        break;
                    case "0001100":
                        interpretacao = "Falha mecânica";
                        break;
                    case "0001101":
                        interpretacao = "Interrompido pelo usuário";
                        break;
                    case "0001110":
                        interpretacao = "Start recebido do MCU";
                        break;
                    case "0001111":
                        interpretacao = "Stop recebido do MCU";
                        tempoDecorrido = 0.0; // Reinicia tempo no stop
                        break;
                    case "0010010":
                        interpretacao = "Timeout de comunicação";
                        break;
                    default:
                        interpretacao = "Código de estado desconhecido";
                        break;
                }
            } else if (tipo.equals("A")) {
                tempoDecorrido += 0.1;
                interpretacao = String.format("Leitura HP10 (t=%.1fs)", tempoDecorrido);
            } else if (tipo.equals("B")) {
                tempoDecorrido += 0.1;
                interpretacao = String.format("Leitura HP07 (t=%.1fs)", tempoDecorrido);
            } else if (tipo.equals("R")) {
                interpretacao = "Número de série da leitora OSL";
            } else if (tipo.equals("T")) {
                interpretacao = "Torre vazia sem dosímetros";
            } else {
                interpretacao = "Tipo de comando desconhecido";
            }

            // Criar diretório baseado na data atual com mês por extenso
            Calendar calendario = Calendar.getInstance();
            int ano = calendario.get(Calendar.YEAR);
            String mesExtenso = new SimpleDateFormat("MMMM", new Locale("pt", "BR")).format(calendario.getTime());
            int dia = calendario.get(Calendar.DAY_OF_MONTH);

            String caminhoBase = "C:/OSLMeter3001A_V3.0/logs";
            String caminhoPastaDia = String.format("%s/%04d/%s/%02d", caminhoBase, ano, mesExtenso, dia);

            File pasta = new File(caminhoPastaDia);
            if (!pasta.exists()) {
                pasta.mkdirs();
            }

            String caminhoLog = caminhoPastaDia + "/log_serial.txt";
            File arquivoLog = new File(caminhoLog);
            boolean novoArquivo = !arquivoLog.exists();

            String linhaLog = String.format("%-20s | %-4s | %-9s | %s", dataHora, tipo, codigo, interpretacao);

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(arquivoLog, true))) {
                if (novoArquivo) {
                    writer.write("=================================================================");
                    writer.newLine();
                    writer.write("ARQUIVO DE LOG DE COMUNICAÇÃO SERIAL");
                    writer.newLine();
                    writer.write("=================================================================");
                    writer.newLine();
                    writer.write("Dispositivo/Sistema: LumiDeteck3001A");
                    writer.newLine();
                    writer.write("Gerado por         : RADinstruments Ltda");
                    writer.newLine();
                    writer.write("Caminho do Log     : " + caminhoLog);
                    writer.newLine();
                    writer.write("=================================================================");
                    writer.newLine();
                    writer.write("Timestamp            | Tipo | Código    | Interpretação");
                    writer.newLine();
                    writer.write("---------------------------------------------------------------");
                    writer.newLine();
                }

                writer.write(linhaLog);
                writer.newLine();

            } catch (IOException e) {
                System.out.println("Erro ao escrever no log: " + e.getMessage());
            }
            arquivoDeTexto += linhaLog + "\r\n";
            stringSerial = ""; // limpa o buffer serial
            contador++;
        }
    }

    // verificar se ha conexao serial
    public void identificarConexao() {
        FileReader arq;
        try {
            arq = new FileReader("C:/OSLMeter3001A_V3.0/serial/comunicacao.txt");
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
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao identificar porta!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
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
            //System.out.println(arquivoTXTComunicacao);

            arquivoTXTComunicacao = "";
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao gravar parâmetros de comunicação!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    void delay_ms(int tempo) {
        try {
            Thread.sleep(tempo);
        } catch (InterruptedException ex) {
            System.out.println("Erro thread delay");
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel10 = new javax.swing.JPanel();
        conectarLeitura = new javax.swing.JButton();
        desconectarLeitura = new javax.swing.JButton();
        jLabel8 = new javax.swing.JLabel();
        portaCOM = new javax.swing.JComboBox();
        jLabel9 = new javax.swing.JLabel();
        velocidadeCOM = new javax.swing.JComboBox();
        jPanel9 = new javax.swing.JPanel();
        comandoTX = new javax.swing.JTextField();
        jScrollPane1 = new javax.swing.JScrollPane();
        receberRX = new javax.swing.JTextArea();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        enviarTX = new javax.swing.JButton();
        limparArquivo = new javax.swing.JButton();
        salvarArquivo = new javax.swing.JButton();
        jPanel1 = new javax.swing.JPanel();
        startLeitura = new javax.swing.JButton();
        stopLeitura = new javax.swing.JButton();
        infoProtocolo = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Maintenance");
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
        });

        jPanel10.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        conectarLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        conectarLeitura.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/conectado_30x30.png"))); // NOI18N
        conectarLeitura.setText("Connect");
        conectarLeitura.setToolTipText("Connect System");
        conectarLeitura.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        conectarLeitura.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        conectarLeitura.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                conectarLeituraActionPerformed(evt);
            }
        });

        desconectarLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        desconectarLeitura.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/desconectado_30x30.png"))); // NOI18N
        desconectarLeitura.setText("Disconnect");
        desconectarLeitura.setToolTipText("Disconnect System");
        desconectarLeitura.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        desconectarLeitura.setEnabled(false);
        desconectarLeitura.setHideActionText(true);
        desconectarLeitura.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        desconectarLeitura.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                desconectarLeituraActionPerformed(evt);
            }
        });

        jLabel8.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel8.setText("COM Port (usb):");

        portaCOM.setEditable(true);
        portaCOM.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        portaCOM.setMaximumRowCount(9);
        portaCOM.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9", "COM10", "COM11", "COM12", "COM13", "COM14", "COM15", "COM16", "COM17", "COM18", "COM19", "COM20", "COM21", "COM22", "COM23", "COM24", "COM25", "COM54", "COM56", "COM82", "COM86", "COM87", " ", " " }));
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

        javax.swing.GroupLayout jPanel10Layout = new javax.swing.GroupLayout(jPanel10);
        jPanel10.setLayout(jPanel10Layout);
        jPanel10Layout.setHorizontalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel10Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel9, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel8, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(portaCOM, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(velocidadeCOM, 0, 0, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(conectarLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(desconectarLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(25, 25, 25))
        );
        jPanel10Layout.setVerticalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel10Layout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(conectarLeitura)
                        .addComponent(desconectarLeitura))
                    .addGroup(jPanel10Layout.createSequentialGroup()
                        .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(portaCOM, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(velocidadeCOM)
                            .addComponent(jLabel9, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jPanel9.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        comandoTX.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        comandoTX.setToolTipText("Enter Command");

        receberRX.setColumns(20);
        receberRX.setRows(5);
        receberRX.setToolTipText("Data Received");
        jScrollPane1.setViewportView(receberRX);

        jLabel1.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel1.setText("TX:");

        jLabel2.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel2.setText("RX:");

        enviarTX.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        enviarTX.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/enviar_28x28.png"))); // NOI18N
        enviarTX.setText("Send");
        enviarTX.setToolTipText("Send Command");
        enviarTX.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        enviarTX.setEnabled(false);
        enviarTX.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        enviarTX.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                enviarTXActionPerformed(evt);
            }
        });

        limparArquivo.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        limparArquivo.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/apagar_28x28.png"))); // NOI18N
        limparArquivo.setText("Clear");
        limparArquivo.setToolTipText("Clear Data");
        limparArquivo.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        limparArquivo.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        limparArquivo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                limparArquivoActionPerformed(evt);
            }
        });

        salvarArquivo.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        salvarArquivo.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/salvar_28x28.png"))); // NOI18N
        salvarArquivo.setText("Salve");
        salvarArquivo.setToolTipText("Save Log File");
        salvarArquivo.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        salvarArquivo.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        salvarArquivo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                salvarArquivoActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel9Layout = new javax.swing.GroupLayout(jPanel9);
        jPanel9.setLayout(jPanel9Layout);
        jPanel9Layout.setHorizontalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addComponent(comandoTX, javax.swing.GroupLayout.PREFERRED_SIZE, 247, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(enviarTX, javax.swing.GroupLayout.PREFERRED_SIZE, 113, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jScrollPane1)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel9Layout.createSequentialGroup()
                        .addComponent(limparArquivo, javax.swing.GroupLayout.PREFERRED_SIZE, 113, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(salvarArquivo, javax.swing.GroupLayout.PREFERRED_SIZE, 113, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(51, Short.MAX_VALUE))
        );
        jPanel9Layout.setVerticalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addGap(24, 24, 24)
                        .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                            .addComponent(jLabel1)
                            .addComponent(comandoTX, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(enviarTX))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jLabel2))
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addGap(76, 76, 76)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 146, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(18, 18, 18)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(limparArquivo, javax.swing.GroupLayout.PREFERRED_SIZE, 39, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(salvarArquivo, javax.swing.GroupLayout.PREFERRED_SIZE, 39, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(26, Short.MAX_VALUE))
        );

        jPanel1.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        startLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        startLeitura.setText("Start");
        startLeitura.setToolTipText("Start Process");
        startLeitura.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        startLeitura.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        startLeitura.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                startLeituraActionPerformed(evt);
            }
        });

        stopLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        stopLeitura.setText("Stop");
        stopLeitura.setToolTipText("Stop Process");
        stopLeitura.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        stopLeitura.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        stopLeitura.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                stopLeituraActionPerformed(evt);
            }
        });

        infoProtocolo.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        infoProtocolo.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/protocolo_23x22.png"))); // NOI18N
        infoProtocolo.setText("Protocol");
        infoProtocolo.setToolTipText("Communication Protocol");
        infoProtocolo.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        infoProtocolo.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        infoProtocolo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                infoProtocoloActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(30, 30, 30)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(startLeitura, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(stopLeitura, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(infoProtocolo, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(29, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(25, 25, 25)
                .addComponent(startLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(stopLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(infoProtocolo, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(27, 27, 27))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel10, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jPanel9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel9, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        setSize(new java.awt.Dimension(676, 448));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void conectarLeituraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_conectarLeituraActionPerformed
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
            receberRX.setText(null);
            comandoTX.setText(null);
            enviarTX.setEnabled(true);
            conectarLeitura.setEnabled(false);
            desconectarLeitura.setEnabled(true);
            portaCOM.setEnabled(false);
            velocidadeCOM.setEnabled(false);

            stringSerial = "";
            contador = 1;

            habilitarEscrita();
            delay_ms(1000);
            // M: modo de operacao - automatico
            // G: ganho PMT 3
            // L: tempo de leitura: 3000 ms
            // P: potencia LED 900mA 100%
            // Z: tempo de zeramento 5000 ms
            // Q: potencia LED 900mA 100%

            enviarUmaString("#S1%M1G3L03000P4Z05000Q4&"); // modo manutenção
            delay_ms(100);

            JOptionPane.showMessageDialog(null, new JLabel("OSLMeter conectado!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        } else if (parametrosComunicacaoTXT[2].equals("conectado")) {
            JOptionPane.showMessageDialog(null, new JLabel("Antes de iniciar manutenção, desconecte de autoteste ou leitura!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }//GEN-LAST:event_conectarLeituraActionPerformed

    private void desconectarLeituraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_desconectarLeituraActionPerformed
        identificarConexao();
        if (parametrosComunicacaoTXT[2].equals("conectado")) {
            flagConexao = false;
            escreverArquivoComunicacao(); // salvar porta de comunicacao COMX
            fecharCom();
            enviarTX.setEnabled(false);
            conectarLeitura.setEnabled(true);
            desconectarLeitura.setEnabled(false);
            conectarLeitura.setEnabled(true);
            portaCOM.setEnabled(true);
            velocidadeCOM.setEnabled(true);

            stringSerial = "";
            contador = 1;
            JOptionPane.showMessageDialog(null, new JLabel("OSLMeter desconectado!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }//GEN-LAST:event_desconectarLeituraActionPerformed

    private void salvarArquivoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_salvarArquivoActionPerformed
        String formato = "dd/MM/yyyy HH:mm:ss";
        String data = new SimpleDateFormat(formato).format(new Date());
        fileChooser.setDialogTitle("Salvar");
        int res = fileChooser.showSaveDialog(this);
        if (res == JFileChooser.APPROVE_OPTION) {
            File arq = fileChooser.getSelectedFile();
            try {
                //chamada do metodo para criar arquivo.txt
                escreverArquivo(arq.getPath());
                JOptionPane.showMessageDialog(null, new JLabel("Arquivo criado com sucesso!", JLabel.CENTER),
                        "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            } catch (Exception ioe) {
                JOptionPane.showMessageDialog(null, new JLabel("Falha ao criar arquivo!", JLabel.CENTER),
                        "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            }
        }
    }//GEN-LAST:event_salvarArquivoActionPerformed

    private void limparArquivoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_limparArquivoActionPerformed
        arquivoDeTexto = "";
        comandoTX.setText("");
        receberRX.setText("");
        JOptionPane.showMessageDialog(null, new JLabel("Campos de dados apagados!", JLabel.CENTER),
                "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
    }//GEN-LAST:event_limparArquivoActionPerformed

    private void enviarTXActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_enviarTXActionPerformed
        habilitarEscrita();
        delay_ms(1000);
        String aux = comandoTX.getText();
        enviarUmaString(aux);
        comandoTX.setText("");

    }//GEN-LAST:event_enviarTXActionPerformed

    private void startLeituraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_startLeituraActionPerformed
        habilitarEscrita();
        delay_ms(1000);
        enviarUmaString("#S1%C0001&"); // iniciar processo
        delay_ms(100);
    }//GEN-LAST:event_startLeituraActionPerformed

    private void stopLeituraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_stopLeituraActionPerformed
        habilitarEscrita();
        delay_ms(1000);
        enviarUmaString("#S1%C0010&"); // interromper processo
        delay_ms(100);
    }//GEN-LAST:event_stopLeituraActionPerformed

    private void infoProtocoloActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_infoProtocoloActionPerformed
        String comandos = ""
                + "#S1%C0001&  -> Iniciar Processo\n"
                + "#S1%C0010&  -> Parar Processo\n"
                + "#S1%C0011&  -> Iniciar Autoteste\n"
                + "#S1%C0100&  -> Descartar Dos. OK\n"
                + "#S1%C0101&  -> Descartar Dos. NOK\n"
                + "#S1%C0110&  -> Confirmar Cod. Barras\n"
                + "#S1%C1000&  -> Iniciar Zeramento\n"
                + "#S1%C1001&  -> Habilitar botão S/S\n"
                + "#S1%C1010&  -> Desabilitar botão S/S";

        JTextArea textArea = new JTextArea(comandos);
        textArea.setEditable(false);
        textArea.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 12));

        JOptionPane.showMessageDialog(null, new JScrollPane(textArea),
                "Comandos", JOptionPane.PLAIN_MESSAGE);
    }//GEN-LAST:event_infoProtocoloActionPerformed

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        identificarConexao();
        if (parametrosComunicacaoTXT[2].equals("conectado")) {
            flagConexao = false;
            escreverArquivoComunicacao(); // salvar porta de comunicacao COMX
            fecharCom();
            enviarTX.setEnabled(false);
            conectarLeitura.setEnabled(true);
            desconectarLeitura.setEnabled(false);
            conectarLeitura.setEnabled(true);
            portaCOM.setEnabled(true);
            velocidadeCOM.setEnabled(true);
            stringSerial = "";
            contador = 1;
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
            java.util.logging.Logger.getLogger(TelaManutencao.class
                    .getName()).log(java.util.logging.Level.SEVERE, null, ex);

        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(TelaManutencao.class
                    .getName()).log(java.util.logging.Level.SEVERE, null, ex);

        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(TelaManutencao.class
                    .getName()).log(java.util.logging.Level.SEVERE, null, ex);

        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(TelaManutencao.class
                    .getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new TelaManutencao().setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTextField comandoTX;
    private javax.swing.JButton conectarLeitura;
    private javax.swing.JButton desconectarLeitura;
    private javax.swing.JButton enviarTX;
    private javax.swing.JButton infoProtocolo;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel10;
    private javax.swing.JPanel jPanel9;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JButton limparArquivo;
    private javax.swing.JComboBox portaCOM;
    private javax.swing.JTextArea receberRX;
    private javax.swing.JButton salvarArquivo;
    private javax.swing.JButton startLeitura;
    private javax.swing.JButton stopLeitura;
    private javax.swing.JComboBox velocidadeCOM;
    // End of variables declaration//GEN-END:variables
}
