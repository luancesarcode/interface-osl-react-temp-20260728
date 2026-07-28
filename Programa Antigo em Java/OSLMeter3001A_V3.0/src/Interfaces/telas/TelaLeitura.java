// *****************************************
/*  
 *   RADinstruments LTDA - LMRI/DEN/UFPE
 *       Sistema OSL Automático V3.0
 *         (C)2025 Charles Nilton
 *      Data: 26/11/2025, hora: 14:41
 */
// *****************************************
package Interfaces.telas;

import java.sql.*;
import net.proteanit.sql.DbUtils;
import gnu.io.CommPortIdentifier;
import gnu.io.SerialPort;
import gnu.io.SerialPortEvent;
import gnu.io.SerialPortEventListener;
import java.io.InputStream;
import java.io.OutputStream;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.UIManager;
import Logs.zip.Compactador;
import Sons.wav.TocarSons;
import com.itextpdf.text.BaseColor;
import java.io.BufferedReader;
import java.io.FileReader;
import javax.swing.plaf.basic.BasicInternalFrameUI;
import javax.swing.JLabel;
import java.io.FileOutputStream;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Font.FontFamily;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Image;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.GrayColor;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.jtattoo.plaf.graphite.GraphiteLookAndFeel;
import java.awt.Color;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Properties;
import javax.swing.BorderFactory;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.*;
import java.util.Timer;
import java.util.TimerTask;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class TelaLeitura extends javax.swing.JFrame implements Runnable, SerialPortEventListener {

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
    private String numeroArquivo[] = new String[4];
    private String parametrosComunicacaoTXT[] = new String[4];
    private String arquivoTXTComunicacao = "";
    private boolean flagConexao = false;
    private int contadorArquivo = 0;
    private String nomePorta = "";
    private String stringSerial = "";
    private QuadroInicial quadroInicial = null;
    private TelaSobre telaSobre = null;
    private TelaAutoteste telaTesteInicial = null;
    private TelaParametros telaParametros = null;
    private TelaResultados telaResultados = null;
    private TelaLogin telaLogin = null;
    private String parametrosLeitura[] = new String[100];
    private int integralOSL_HP10 = 0;
    private int integralOSL_HP10_branco_cal = 0;
    private int integralOSL_HP007 = 0;
    private int integralOSL_HP007_branco_cal = 0;
    private int linhaTabela = 0;
    private JFileChooser fileChooser = new JFileChooser();
    private TocarSons som;
    private Timer threadTorre;
    private int delayTorre = 0;    // 0 seg
    private int tempoTorre = 500;  // 500 mseg
    private ImageIcon caminhoIcon;
    private String ultimoIDdosimetro = "";
    private String numSerieLeitora = "";
    private String iconeLeitura = "C:/OSLMeter3001A_V3.0/src/ImagensPNG/";
    private String imageName = "C:/OSLMeter3001A_V3.0/src/Gifs/";
    private String success = "C:/OSLMeter3001A_V3.0/sonsWav/success.wav";  // 2s
    private String alert = "C:/OSLMeter3001A_V3.0/sonsWav/alert.wav";      // 3s
    private int numCiclos = 0;
    private String ecc_Hp007AUX, ecc_Hp10AUX, bg_Hp007AUX, bg_Hp10AUX, rcf_ReaderAUX = "0";
    private String liquido_Hp007AUX, liquido_Hp10AUX;
    private double liquidoMedio = 0.0;
    private int area_linhaBaseHp10 = 2000;  // area minima
    private int area_linhaBaseHp007 = 2000; // area minima
    private double media_hp10_liquida = 0;
    private double media_hp007_liquida = 0;
    private boolean flag_releitura = false;
    private boolean flag_saturacao = false;
    private boolean dosimetro_cadastrado = false;
    private double media_geral_cal = 0;
    private final String ROOT_LOG_PATH = "C:/OSLMeter3001A_V3.0/logs";
    private final String HEADER
            = "=================================================================\n"
            + "HISTÓRICO DE ERROS DO SISTEMA OSL\n"
            + "=================================================================\n"
            + "Dispositivo/Sistema : LumiDeteck3001A\n"
            + "Gerado por          : RADinstruments Ltda\n"
            + "Caminho do Log      : %s\n"
            + "=================================================================\n"
            + "Data-hora           |   Descrição do erro\n"
            + "---------------------------------------------------------------\n";
    //---------------------
    // calibracao
    private int maiorArea_cal = 150000; // dose 1mSv (maior)
    private int menorArea_cal = 20000; // 1000000 - nao ok  // 20000 - ok, dose 1mSv (menor)008000063
    //---------------------
    private static final String URL = "jdbc:mysql://127.0.0.1:3306/bd_osl_reader_auto"; // Endereco e nome banco de dados
    private static final String USER = "root";  // nome usuario
    private static final String PASS = "admin"; // senha 
    private static final String DRIVER = "com.mysql.cj.jdbc.Driver"; // nome driver
    Connection con = null;
    PreparedStatement pst = null;
    ResultSet rs = null;

    //Aziel
    private boolean flag_time_out = false;

    public TelaLeitura() {
        try {
            String caminhoAbsolutoImagem = "C:/OSLMeter3001A_V3.0/"
                    + "src/ImagensPNG/OSLmeter_32x29.png";
            setIconImage(new ImageIcon(caminhoAbsolutoImagem).getImage());
            initComponents();
            inicializarTelas();

            this.setSize(1360, 768);   // meu PC
            //this.setSize(1920, 1080);  // RAD PC
            this.setLocationRelativeTo(null);
            //this.setExtendedState(MAXIMIZED_BOTH);

            identificarArqNum();
            identificarConexao();
            tituloLeitura.setVisible(true);
            statusLeitura.setVisible(true);
            statusStop.setVisible(false);

        } catch (Exception e) {
            // mensagem de erro 
            JOptionPane.showMessageDialog(null, new JLabel("Failed to initialize OSLMeter3001A!", JLabel.CENTER),
                    "System Message", JOptionPane.PLAIN_MESSAGE);
            System.exit(0);
        }
    }

    public void inicializarTelas() {
        // quadroInicial
        //----------------------------------------------------------------------
        quadroInicial = new QuadroInicial();
        painelDesktop.add(this.quadroInicial);
        ((BasicInternalFrameUI) this.quadroInicial.getUI()).setNorthPane(null);
        //quadroInicial.setBorder(null);//retirar bordas
        //quadroInicial.setBorder(BorderFactory.createRaisedSoftBevelBorder());
        quadroInicial.setBorder(BorderFactory.createEtchedBorder());
        quadroInicial.setSize(1080, 640); // largura e altura 
        quadroInicial.setVisible(true);
        //----------------------------------------------------------------------
        // telas
        telaTesteInicial = new TelaAutoteste();
        telaParametros = new TelaParametros();
        telaResultados = new TelaResultados();
        telaLogin = new TelaLogin();
        telaSobre = new TelaSobre();
        idDosimetro.requestFocus();
        //----------------------------------------------------------------------
        idDosimetro.requestFocus();
        idDosimetro.setBackground(new Color(224, 224, 224)); // colocar cor padrão da janela
        som = new TocarSons();  // sons da leitora
        caminhoIcon = new ImageIcon("C:/OSLMeter3001A_V3.0/src/Gifs/0.png"); // torre vazia
    }

    public void get_dadosDosimetro() {
        ecc_Hp10AUX = "1";
        ecc_Hp007AUX = "1";
        bg_Hp10AUX = "0";
        bg_Hp007AUX = "0";
        rcf_ReaderAUX = "1";

        String IDAtual = idDosimetro.getText(); // dado lido em tempo real
        String ID_reader = numSerieLeitora;     // dado informado pelo equipamento

        String sqlECC = "SELECT ecc_Hp10, ecc_Hp007 FROM ecc_dosimetros WHERE dosimeter_id = ?";
        String sqlBranco = "SELECT hp10_bg, hp007_bg FROM historico_branco WHERE dosimeter_id = ? ORDER BY time_bg DESC LIMIT 1";
        String sqlRCF = "SELECT reader_rcf FROM leitoras_osl WHERE reader_id = ?";

        try (Connection con = DriverManager.getConnection(URL, USER, PASS)) {
            Class.forName(DRIVER);

            if (!modoZerador.isSelected()) {
                // ECC
                try (PreparedStatement pstECC = con.prepareStatement(sqlECC)) {
                    pstECC.setString(1, IDAtual);
                    try (ResultSet rsECC = pstECC.executeQuery()) {
                        if (rsECC.next()) {
                            ecc_Hp10AUX = rsECC.getString("ecc_Hp10");
                            ecc_Hp007AUX = rsECC.getString("ecc_Hp007");
                            dosimetro_cadastrado = true;
                        } else {
                            dosimetro_cadastrado = false;
                        }
                    }
                }

                // Valores default se nulos
                if (ecc_Hp10AUX == null) {
                    ecc_Hp10AUX = "0";
                }
                if (ecc_Hp007AUX == null) {
                    ecc_Hp007AUX = "0";
                }

                // Branco - buscar o mais recente pela data
                try (PreparedStatement pstBranco = con.prepareStatement(sqlBranco)) {
                    pstBranco.setString(1, IDAtual);
                    try (ResultSet rsBranco = pstBranco.executeQuery()) {
                        if (rsBranco.next()) {
                            bg_Hp10AUX = rsBranco.getString("hp10_bg");
                            bg_Hp007AUX = rsBranco.getString("hp007_bg");
                        }
                    }
                }

                // Valores default se nulos
                if (bg_Hp10AUX == null) {
                    bg_Hp10AUX = "0";
                }
                if (bg_Hp007AUX == null) {
                    bg_Hp007AUX = "0";
                }
            }
            // RCF
            try (PreparedStatement pstRCF = con.prepareStatement(sqlRCF)) {
                pstRCF.setString(1, ID_reader);
                try (ResultSet rsRCF = pstRCF.executeQuery()) {
                    if (rsRCF.next()) {
                        rcf_ReaderAUX = rsRCF.getString("reader_rcf");
                    }
                }
            }
            // Valores default se nulos
            if (rcf_ReaderAUX == null) {
                rcf_ReaderAUX = "0";
            }

        } catch (SQLException se) {
            System.err.println("Database error: " + se.getMessage());
            registrarErro("Database error");
        } catch (ClassNotFoundException ce) {
            System.err.println("JDBC driver not found: " + ce.getMessage());
            registrarErro("JDBC driver not found");
        }

        // Debug opcional
//        System.out.println("Verificando dosímetro: " + IDAtual);
//        System.out.println("ECC HP10: " + ecc_Hp10AUX);
//        System.out.println("ECC HP007: " + ecc_Hp007AUX);
//        System.out.println("BG HP10: " + bg_Hp10AUX);
//        System.out.println("BG HP007: " + bg_Hp007AUX);
//        System.out.println("RCF: " + rcf_ReaderAUX);
    }

    public void set_dadosDosimetro(String data, String id, int hp10, int hp007, String status) {
        String query;
        String table;

        if ("Need to Erase".equals(status)) {
            table = "historico_dose";
            query = "INSERT INTO " + table + " (time_dos, dosimeter_id, hp10_dos, hp007_dos, status_dos) VALUES (?, ?, ?, ?, ?)";
        } else if ("Ready to Use".equals(status)) {
            table = "historico_branco";
            query = "INSERT INTO " + table + " (time_bg, dosimeter_id, hp10_bg, hp007_bg, status_bg) VALUES (?, ?, ?, ?, ?)";
        } else {
            System.out.println("Invalid status: " + status);
            registrarErro("Invalid status: " + status);
            return;
        }

        try {
            Class.forName(DRIVER);
            try (Connection con = DriverManager.getConnection(URL, USER, PASS);
                    PreparedStatement pst = con.prepareStatement(query)) {

                pst.setString(1, data);
                pst.setString(2, id);
                pst.setInt(3, hp10);
                pst.setInt(4, hp007);
                pst.setString(5, status);

                int r = pst.executeUpdate();
                if (r == 1) {
                    // System.out.println("Registro inserido com sucesso na tabela " + table);
                }

            }
        } catch (SQLException se) {
            System.err.println("Error connecting/inserting into the database: " + se.getMessage());
            registrarErro("Error connecting/inserting into the database");
        } catch (ClassNotFoundException ce) {
            System.err.println("JDBC driver not found: " + ce.getMessage());
            registrarErro("JDBC driver not found");
        }
    }

    public void get_dadosCalibracao() {
        String IDAtual = idDosimetro.getText();
        double somaHp10 = 0.0;
        double somaHp007 = 0.0;
        int contador = 0;

        String query = "SELECT hp10_liquida, hp007_liquida FROM calibracao_1mSv WHERE dosimeter_id = ?";

        try {
            Class.forName(DRIVER);
            try (Connection con = DriverManager.getConnection(URL, USER, PASS);
                    PreparedStatement pst = con.prepareStatement(query)) {

                pst.setString(1, IDAtual);
                try (ResultSet rs = pst.executeQuery()) {
                    while (rs.next()) {
                        String hp10Str = rs.getString("hp10_liquida");
                        String hp007Str = rs.getString("hp007_liquida");

                        try {
                            double hp10 = Double.parseDouble(hp10Str);
                            double hp007 = Double.parseDouble(hp007Str);

                            somaHp10 += hp10;
                            somaHp007 += hp007;
                            contador++;
                        } catch (NumberFormatException nfe) {
                            System.err.println("Valor inválido: " + hp10Str + ", " + hp007Str);
                        }
                    }
                }

                if (contador > 0) {
                    double mediaHp10 = somaHp10 / contador;
                    double mediaHp007 = somaHp007 / contador;

                    // Armazena nos auxiliares
                    liquido_Hp10AUX = String.format(Locale.US, "%.2f", mediaHp10);
                    liquido_Hp007AUX = String.format(Locale.US, "%.2f", mediaHp007);
                } else {
                    liquido_Hp10AUX = "0.0";
                    liquido_Hp007AUX = "0.0";
                }

            }
        } catch (SQLException se) {
            System.err.println("Erro no banco de dados: " + se.getMessage());
        } catch (ClassNotFoundException ce) {
            System.err.println("Driver JDBC não encontrado: " + ce.getMessage());
        }
    }

    public void media_liquida(String IDAtual, double hp10_1msv, double hp007_1msv) {
        String datePot = "dd/MM/yyyy HH:mm:ss";
        String dataHora_pot = new SimpleDateFormat(datePot).format(new Date());

        String dateEn = "yyyy/MM/dd HH:mm:ss";
        String dataHora_en = new SimpleDateFormat(dateEn).format(new Date());

        String query;
        String table;

        table = "calibracao_1mSv"; // alterar
        query = "INSERT INTO " + table + " (time_liquida, dosimeter_id, hp10_liquida, hp007_liquida) VALUES (?, ?, ?, ?)";

        try {
            Class.forName(DRIVER);
            try (Connection con = DriverManager.getConnection(URL, USER, PASS);
                    PreparedStatement pst = con.prepareStatement(query)) {

                pst.setString(1, dataHora_en);
                pst.setString(2, IDAtual);
                pst.setDouble(3, hp10_1msv);
                pst.setDouble(4, hp007_1msv);

                int r = pst.executeUpdate();
                if (r == 1) {
                    // System.out.println("Registro inserido com sucesso na tabela " + table);
                }
            }
        } catch (SQLException se) {
            System.err.println("Error connecting/inserting into the database: " + se.getMessage());
            registrarErro("Error connecting/inserting into the database");
        } catch (ClassNotFoundException ce) {
            System.err.println("JDBC driver not found: " + ce.getMessage());
            registrarErro("JDBC driver not found");
        }

        //get dados calibração
        query = "SELECT AVG(hp10_liquida), AVG(hp007_liquida) from (SELECT dosimeter_id, hp10_liquida, hp007_liquida FROM (SELECT *, ROW_NUMBER() "
                + "OVER(PARTITION BY dosimeter_id ORDER BY time_liquida DESC) AS rn FROM calibracao_1mSv) "
                + "AS sub WHERE rn = 1) as prin"; //pega os dados mais recentes inseridos na tabela
        //query = "SELECT AVG(hp10_liquida), AVG(hp007_liquida) FROM calibracao_1mSv";

        double hp10_liquida_media_int = 0;
        double hp007_liquida_media_int = 0;
        boolean sucesso_adquirir_media = false;
        try {
            Class.forName(DRIVER);
            try (Connection con = DriverManager.getConnection(URL, USER, PASS);
                    PreparedStatement pst = con.prepareStatement(query)) {

                try (ResultSet rs = pst.executeQuery()) {
                    while (rs.next()) {
                        String hp10_liquida_media_str = rs.getString("AVG(hp10_liquida)");
                        String hp007_liquida_media_str = rs.getString("AVG(hp007_liquida)");

                        try {
                            hp10_liquida_media_int = Double.parseDouble(hp10_liquida_media_str);
                            hp007_liquida_media_int = Double.parseDouble(hp007_liquida_media_str);
                            sucesso_adquirir_media = true;
                        } catch (NumberFormatException nfe) {
                            System.err.println("Valor inválido: " + hp10_liquida_media_str + ", " + hp007_liquida_media_str);
                            registrarErro("Invalid value: dosimeter net area");
                        }
                    }
                }
            }
        } catch (SQLException se) {
            System.err.println("Erro no banco de dados: " + se.getMessage());
            registrarErro("Database error");
        } catch (ClassNotFoundException ce) {
            System.err.println("Driver JDBC não encontrado: " + ce.getMessage());
            registrarErro("JDBC driver not found");
        }

        media_hp10_liquida = hp10_liquida_media_int;
        media_hp007_liquida = hp007_liquida_media_int;
        media_geral_cal = (hp10_liquida_media_int + hp007_liquida_media_int) / 2;

        //System.out.println("media hp10: " + media_hp10_liquida + ", media hp007:" + media_hp007_liquida);
    }

    public void set_recalcular_ecc() {
        String datePot = "dd/MM/yyyy HH:mm:ss";
        String dataHora_pot = new SimpleDateFormat(datePot).format(new Date());

        String dateEn = "yyyy/MM/dd HH:mm:ss";
        String dataHora_en = new SimpleDateFormat(dateEn).format(new Date());

        String query = "SELECT dosimeter_id, hp10_liquida, hp007_liquida FROM (SELECT *, ROW_NUMBER() "
                + "OVER(PARTITION BY dosimeter_id ORDER BY time_liquida DESC) AS rn FROM calibracao_1mSv) "
                + "AS sub WHERE rn = 1 ";

        try {
            Class.forName(DRIVER);
            try (Connection con = DriverManager.getConnection(URL, USER, PASS);
                    PreparedStatement pst = con.prepareStatement(query);
                    ResultSet rs = pst.executeQuery()) {

                while (rs.next()) {
                    String dosimeter_id = rs.getString("dosimeter_id");
                    double hp10_liquida = Double.parseDouble(rs.getString("hp10_liquida"));
                    double hp007_liquida = Double.parseDouble(rs.getString("hp007_liquida"));

                    //System.out.println("media_geral_cal: " + media_geral_cal + " hp10_liquida:" + hp10_liquida + " hp007_liquida:" + hp007_liquida);
                    double novoECC_hp10 = media_geral_cal / hp10_liquida;
                    double novoECC_hp007 = media_geral_cal / hp007_liquida;

                    //System.out.println("hp10: " + novoECC_hp10 + " hp007:" + novoECC_hp007);
                    // Verifica se o dosímetro já existe na tabela ecc_dosimetros
                    String verifica = "SELECT COUNT(*) FROM ecc_dosimetros WHERE dosimeter_id = ?";
                    try (PreparedStatement pstVerifica = con.prepareStatement(verifica)) {
                        pstVerifica.setString(1, dosimeter_id);
                        ResultSet rsVerifica = pstVerifica.executeQuery();
                        rsVerifica.next();
                        int count = rsVerifica.getInt(1);

                        if (count > 0) {
                            // UPDATE se já existe
                            String update = "UPDATE ecc_dosimetros SET ecc_Hp10 = ?, ecc_Hp007 = ? WHERE dosimeter_id = ?";
                            try (PreparedStatement pstUpdate = con.prepareStatement(update)) {
                                pstUpdate.setDouble(1, novoECC_hp10);
                                pstUpdate.setDouble(2, novoECC_hp007);
                                pstUpdate.setString(3, dosimeter_id);
                                pstUpdate.executeUpdate();
                            }
                        } else {
                            // INSERT se não existe
                            String insert = "INSERT INTO ecc_dosimetros (dosimeter_id, ecc_Hp10, ecc_Hp007, begin_date) VALUES (?, ?, ?, ?)";
                            try (PreparedStatement pstInsert = con.prepareStatement(insert)) {
                                pstInsert.setString(1, dosimeter_id);
                                pstInsert.setDouble(2, novoECC_hp10);
                                pstInsert.setDouble(3, novoECC_hp007);
                                pstInsert.setString(4, dataHora_en);
                                pstInsert.executeUpdate();
                            }
                        }
                    }
                }
            }
        } catch (SQLException se) {
            System.err.println("Erro no banco de dados: " + se.getMessage());
        } catch (ClassNotFoundException ce) {
            System.err.println("Driver JDBC não encontrado: " + ce.getMessage());
        }

        atualizar_rcf();
    }

    public void atualizar_rcf() {
        String readerId = numSerieLeitora;    // N/S: 3001A01 Numero de serie

        // calculo do fator de calibracao
        double novo_rcf = 1.0 / media_geral_cal;
        // -----------------

        String query = "UPDATE leitoras_osl SET reader_rcf = ? WHERE reader_id = ?";

        try {
            // Carrega o driver JDBC (se ainda necessário)
            Class.forName(DRIVER);

            try (Connection con = DriverManager.getConnection(URL, USER, PASS);
                    PreparedStatement pst = con.prepareStatement(query)) {

                pst.setDouble(1, novo_rcf);   // Valor numérico
                pst.setString(2, readerId);   // ID da leitora a ser atualizada

                int linhasAfetadas = pst.executeUpdate();

                if (linhasAfetadas == 1) {
                    //System.out.println("RCF atualizado com sucesso para o leitor: " + readerId);
                } else {
                    System.err.println("Leitor OSL não encontrado: " + readerId);
                    registrarErro("OSL Reader not found");
                }

            }
        } catch (SQLException se) {
            System.err.println("Erro ao atualizar o RCF no banco de dados: " + se.getMessage());
            registrarErro("Error updating RCF in the database");
        } catch (ClassNotFoundException ce) {
            System.err.println("Driver JDBC não encontrado: " + ce.getMessage());
            registrarErro("JDBC driver not found");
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
            JOptionPane.showMessageDialog(null, new JLabel("Failed to detect communication port! "
                    + "Please check the connection or port settings.", JLabel.CENTER),
                    "System Message", JOptionPane.CLOSED_OPTION);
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
            //cp = CommPortIdentifier.getPortIdentifier(parametrosComunicacao[0]); //portaCOM.getSelectedItem().toString()
            cp = CommPortIdentifier.getPortIdentifier(nomePorta);
            if (cp == null) {
                //System.out.println("Erro na porta");
                registrarErro("Error on the serial port");
                idPortaOk = false;
            }
            idPortaOk = true;
        } catch (Exception e) {
            //System.out.println("Erro no ID da porta");
            registrarErro("Serial port ID error");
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
            JOptionPane.showMessageDialog(null, new JLabel("Failed to connect to the system!", JLabel.CENTER),
                    "System Message", JOptionPane.PLAIN_MESSAGE);
            JOptionPane.showMessageDialog(null, " Check the serial port in:\n  "
                    + "(1) Control Panel;\n  "
                    + "(2) System;\n  "
                    + "(3) Device Manager;\n  "
                    + "(4) Port (COM e LPT);\n  "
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
                //System.out.println("Erro no fluxo de dados");
                registrarErro("Error in serial data flow");
            }
            try {
                porta.addEventListener(this);

            } catch (Exception e) {
                //System.out.println("Erro ao receber dados");
                registrarErro("Error receiving serial data");
            }
            porta.notifyOnDataAvailable(true);
            try {
                threadLeitura = new Thread(this);
                threadLeitura.start();
                run();

            } catch (Exception e) {
                //System.out.println("Erro na thread serial");
                registrarErro("Erro na thread serial");
            }
        }
    }

    public void enviarUmaString(String msg) {
        if (escrita == true) {
            try {
                saida = porta.getOutputStream();
                saida.write(msg.getBytes());
                //System.out.println(msg); // comando enviado...
                Thread.sleep(100);
                saida.flush();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, new JLabel("Failed to communicate with OSLMeter3001A!", JLabel.CENTER),
                        "System Message", JOptionPane.PLAIN_MESSAGE);
                registrarErro("Failed to communicate with OSL Reader");
                System.exit(0);
            }
        } else {
            JOptionPane.showMessageDialog(null, new JLabel("Serial command sending failed!", JLabel.CENTER),
                    "System Message", JOptionPane.CLOSED_OPTION);
            System.exit(0);
        }
    }

    public void run() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            //System.out.println("Erro na thread serial");
            registrarErro("Erro na thread serial");
        }
    }

    // monitor de eventos seriais 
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
                        System.out.println("Failed to read from serial port");
                        registrarErro("Failed to read from serial port");
                    }
                }
                setPalavra(new String(bufferLeitura));

                break;
        }
    }

    public void fecharCom() {
        try {
            porta.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Failed to close serial port: ", JLabel.CENTER),
                    "System Message", JOptionPane.CLOSED_OPTION);
        }
    }

    public String obterPorta() {
        return nomePorta;
    }

    public int obterBaudrate() {
        return baudrate;
    }

    public void dadosTempoReal(char caracter) {
        DecimalFormat df = new DecimalFormat("#,##0.000");
        String dadoAUX = "";
        String infoAUX = "";

        // ---------------------------------------------------------------------
        //             index   =  0  1  2  3  4  5  6  7  8  9  10 11 12
        //             comand  =  #  S  1  %  C  X  X  X  X  &
        // protocolo : hp10    =  #  L  1  %  A  X  X  X  X  X  X  X  &
        //             hp007   =  #  L  1  %  B  X  X  X  X  X  X  X  &
        //             info    =  #  L  1  %  I  X  X  X  X  X  X  X  &
        // ---------------------------------------------------------------------
        stringSerial += caracter;
        try {
            // verifica fim da palavra serial
            if (caracter == '&') {
                System.out.println(stringSerial);

                // identificacao da leitora OSL
                if (stringSerial.substring(4, 5).equals("R")) {
                    infoAUX = stringSerial.substring(5, 12);
                    // Numero de serie leitora OSL
                    numSerieLeitora = infoAUX;
                    //System.out.println("N/S: " + numSerieLeitora);
                }

                // maquina de estados da maquina
                if (stringSerial.substring(4, 5).equals("I")) {
                    infoAUX = stringSerial.substring(5, 12);

                    // estado 0: iniciar processo
                    if (infoAUX.equals("0000000")) {
                        botao_iniciar.setEnabled(true);
                        modoZerador.setEnabled(true);
                        //modificação aziel melo 26/11/2025 com o objetivo de que o botão seja habilitado4
			habilitarEscrita();
                        delay_ms(1000);
                        enviarUmaString("#S1%C1001&");
                        System.out.println("#S1%C1001&");
                        delay_ms(100);
                    }
                    // estado 1: colocar  motores na origem
                    if (infoAUX.equals("0000001")) {
                        tituloLeitura.setText("Read Dosimeter");
                        statusLeitura.setText("Set Origin Position.");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "getInfo_32x32" + ".png"));
                    }
                    // estado 2: remover dosimetro do cartucho
                    if (infoAUX.equals("0000010")) {
                        thread_GifTorre();
                        tituloLeitura.setText("Getting Dosimeter");
                        statusLeitura.setText("Removing from Cartridge.");
                        idDosimetro.setEditable(true);
                        idDosimetro.setText("");
                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "pontoOrigem_32x32" + ".png"));
                    }
                    // estado 3: ler codigo de barras do dosimetro
                    if (infoAUX.equals("0000011")) {
                        flag_releitura = false;
                        tituloLeitura.setText("Reading Barcode");
                        statusLeitura.setText("Attention: Do not remove cursor (ID)!");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "lerCodigoBarras_32x32" + ".png"));
                    }
                    // estado 4: enviar comando ao MCU sobre codigo de barras
                    if (infoAUX.equals("0000100")) {
                        flag_saturacao = false;
                        if (idDosimetro.getText().equals("")) {
                            System.out.println("Nao ha codigo de barras!");

                            // Não há codigo de barras 
                            habilitarEscrita();
                            delay_ms(1000);
                            enviarUmaString("#S1%C0101&");
                            System.out.println("#S1%C0101&");
                            delay_ms(100);

                            mostrarMensagemAutoFechamento("Barcode Error!", "System Warning", 4000, JOptionPane.ERROR_MESSAGE);
                            registrarErro("Barcode Error!");
                        } else {
                            // Há codigo de barras, mas não esta cadastrado no BD
                            if (!dosimetro_cadastrado) {
                                System.out.println("Dosimetro nao cadastrado!");

                                // verifica se está no modo calibração
                                if (parametrosLeitura[3].equals("2")) {
                                    // Enviar comando para prosseguir, ID será cadastrado no BD
                                    habilitarEscrita();
                                    delay_ms(1000);
                                    enviarUmaString("#S1%C0110&");
                                    System.out.println("#S1%C0110&");
                                    delay_ms(100);
                                } else {
                                    if (!modoZerador.isSelected()) {
                                        // Enviar comando para descartar, ID não está cadastrado no BD
                                        habilitarEscrita();
                                        delay_ms(1000);
                                        enviarUmaString("#S1%C0101&");
                                        System.out.println("#S1%C0101&");
                                        delay_ms(100);
                                        mostrarMensagemAutoFechamento("Dosimeter not found!", "System Warning", 4000, JOptionPane.ERROR_MESSAGE);
                                    }
                                }
                            } else {
                                // ID cadastrado no BD
                                //System.out.println("ID cadastrado no BD");
                                habilitarEscrita();
                                delay_ms(1000);
                                enviarUmaString("#S1%C0110&");
                                System.out.println("#S1%C0110&");
                                delay_ms(100);
                            }
                        }

                        idDosimetro.setEditable(false);
                        tituloLeitura.setText("Reading Dose");
                        statusLeitura.setText("Wait a moment ... ");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "grafico_32x32" + ".png"));
                    }
                    // estado 5: colocar dados na tabela no fim de cada dosimetro 
                    if (infoAUX.equals("0000101")) {
//                        Object ultimaLinha = getValorUltimaLinha(tabelaLeitura, 1);
//                        String valorStr = (ultimaLinha != null) ? ultimaLinha.toString() : "";
//
//                        if (!(valorStr.equals(idDosimetro.getText()))) {
//                            if (!flag_time_out) {
//                                // mostrar dados para o usuario
//                                dadosCompletos();
//                            }
//                        }
                        //------------------------
                        // mostrar dados para o usuario
                        dadosCompletos();
                        flag_releitura = true;

                        // liberar fluxo de execução
                        habilitarEscrita();
                        delay_ms(1500);
                        enviarUmaString("#S1%C1000&");
                        delay_ms(100);
                        System.out.println("#S1%C1000&");

                        flag_time_out = false;
                    }
                    // estado 6: fazer apagamento do dosimetro
                    if (infoAUX.equals("0000110")) {
                        tituloLeitura.setText("Erasing Dosimeter");
                        statusLeitura.setText("Wait a few seconds .... ");
                        dadosLeitura.setText("...");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "lampara_32x32" + ".png"));
                    }
                    // estado 7: fazer releitura dos dosimetros 
                    if (infoAUX.equals("0000111")) {
                        flag_saturacao = false;
                        tituloLeitura.setText("Checking Dosimeter");
                        statusLeitura.setText("Wait a moment ... ");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "grafico_32x32" + ".png"));
                    }
                    // estado 8: exibir resultados releitura dos dosimetros
                    if (infoAUX.equals("0001000")) {
                        // modo de operação calibração: "2"
                        if (parametrosLeitura[3].equals("2")) {
                            flag_releitura = true;
                            int valor_liquido_hp10 = integralOSL_HP10 - integralOSL_HP10_branco_cal;
                            int valor_liquido_hp007 = integralOSL_HP007 - integralOSL_HP007_branco_cal;

                            if (valor_liquido_hp10 >= menorArea_cal && valor_liquido_hp10 <= maiorArea_cal
                                    && valor_liquido_hp007 >= menorArea_cal && valor_liquido_hp007 <= maiorArea_cal) {
                                // calculo da media liquida geral
                                media_liquida(idDosimetro.getText(), valor_liquido_hp10, valor_liquido_hp007);
                                // calculo do ecc e rcf dos dosimetros
                                set_recalcular_ecc();
                            } else {
                                System.out.println("Dose fora da calibração: 1,0 mSv!");
                                registrarErro("Dose out of calibration: 1.0 mSv!");
                            }
                        }

                        // colocar dados na tabela no fim de cada dosimetro
                        Object valorPenultima = getValorPenultimaLinha(tabelaLeitura, 1);
                        String valorStr = (valorPenultima != null) ? valorPenultima.toString() : "";
                        if (!(valorStr.equals(idDosimetro.getText()))) {
                            if (!flag_time_out) {
                                // mostrar dados para o usuario
                                dadosCompletos();
                            }
                        }
                        //----------------
                        integralOSL_HP10 = 0;
                        integralOSL_HP007 = 0;
                        integralOSL_HP10_branco_cal = 0;
                        integralOSL_HP007_branco_cal = 0;

                        habilitarEscrita();
                        delay_ms(2000);
                        enviarUmaString("#S1%C0100&"); // descarte ok

                        flag_time_out = false;
                        //enviarUmaString("#S1%C0101&"); // descarte não ok
                        delay_ms(100);
                    }
                    // estado 9: removendo o dosimetro da leitora 
                    if (infoAUX.equals("0001001")) {
                        tituloLeitura.setText("Ejecting Dosimeter");
                        statusLeitura.setText("Wait a moment ...");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "ejetar_32x32" + ".png"));
                    }
                    // estado 10: removendo o dosimetro da leitora
                    if (infoAUX.equals("0001010")) {
                        tituloLeitura.setText("Getting Dosimeter");
                        statusLeitura.setText("Attention: Do not open Cartridge!");

                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "leituraOK_32x32" + ".png"));
                        iconeTorre.setIcon(new javax.swing.ImageIcon(imageName + 0 + ".png"));

                        dadosLeitura.setText("...");
                        idDosimetro.setEditable(true);
                        idDosimetro.setText("");
                        threadTorre.cancel();
                        botao_relatorioDose.setEnabled(true);

                        if (parametrosLeitura[3].equals("2")) {
                            leitura_Hp.setText("CALIBRATING");
                        } else {
                            leitura_Hp.setText("Hp(10) mSv");
                        }
                    }
                    // estado 11: aguardar nova recarga, sem dosimetro no cartucho
                    if (infoAUX.equals("0001011")) {
                        tituloLeitura.setText("Waiting for Dosimeters");
                        statusLeitura.setText("Load Cartridge!");
                        if (sonsLeitura.getText().equals("ON")) {
                            som.iniciarWav(alert);   // fim de processo
                        }

                        botao_conectar.setEnabled(false);
                        botao_desconectar.setEnabled(true);
                        botao_iniciar.setEnabled(true);
                        botao_parar.setEnabled(false);
                        idDosimetro.requestFocus();

                        JOptionPane.showMessageDialog(null, new JLabel("Empty Cartridge! ", JLabel.CENTER),
                                "System Message", JOptionPane.CLOSED_OPTION);
                    }
                    // aviso 1: falha mecânica detectada
                    if (infoAUX.equals("0001100")) {
                        JOptionPane.showMessageDialog(
                                null,
                                new JLabel("<html>Mechanical blockage detected!<br>Please restart the OSL reader.</html>", JLabel.CENTER),
                                "System Message",
                                JOptionPane.CLOSED_OPTION
                        );
                        botao_conectar.setEnabled(false);
                        botao_desconectar.setEnabled(true);
                        botao_iniciar.setEnabled(false);
                        botao_parar.setEnabled(false);
                    }
                    // aviso 2: processo interrompido pelo usuário
                    if (infoAUX.equals("0001101")) {
                        botao_conectar.setEnabled(false);
                        botao_desconectar.setEnabled(true);
                        botao_iniciar.setEnabled(true);
                        botao_parar.setEnabled(false);
                        modoZerador.setEnabled(true);
                        tituloLeitura.setVisible(true);
                        statusLeitura.setVisible(true);
                        statusStop.setVisible(false);

                        tituloLeitura.setText("Read Dosimeter");
                        statusLeitura.setText("Press Start Button!");
                        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "setaDireita_32x32" + ".png"));

                        idDosimetro.requestFocus();
                    }
                    // aviso 3: comando start recebido do MCU
                    if (infoAUX.equals("0001110")) {
                        comandoStart();
                    }
                    // aviso 4: comando stop recebido do MCU
                    if (infoAUX.equals("0001111")) {
                        comandoStop();
                    }
                    // estado 12: exibir leitura Hp10
                    if (infoAUX.equals("0010000")) {
                        flag_saturacao = false;
                        // modo de operação calibração: "2"
                        if (parametrosLeitura[3].equals("2")) {
                            //System.out.println("Modo de Operacao: " + parametrosLeitura[3]);
                            leitura_Hp.setText("CALIBRATING");

                        } else {  // modo de leitura automática: "1"
                            leitura_Hp.setText("Hp(10) mSv");
                            dadosLeitura.setText(df.format(calcularDoseHp10()).replace(",", "."));
                        }
                    }
                    // estado 13: exibir leitura Hp007
                    if (infoAUX.equals("0010001")) {
                        flag_saturacao = false;
                        // modo de operação calibração: "2"
                        if (parametrosLeitura[3].equals("2")) {
                            //System.out.println("Modo de Operacao: " + parametrosLeitura[3]);
                            leitura_Hp.setText("CALIBRATING");

                        } else {  // modo de leitura automática: "1"
                            leitura_Hp.setText("Hp(0.07) mSv");
                            dadosLeitura.setText(df.format(calcularDoseHp007()).replace(",", "."));
                        }
                    }
                    // Aviso: time_out
                    if (infoAUX.equals("0010010")) {
                        flag_time_out = true;
                    }
                }
                // Leitura 1: dados em tempo real hp10
                if (stringSerial.substring(4, 5).equals("A")) {
                    dadoAUX = stringSerial.substring(5, 14);

                    // modo de operação calibração: "2"
                    if (parametrosLeitura[3].equals("2")) {
                        if (flag_releitura) {
                            integralOSL_HP10_branco_cal += Integer.parseInt(dadoAUX);
                            //System.out.println("Branco_HP10_cal:" + integralOSL_HP10_branco_cal);
                        } else {
                            integralOSL_HP10 += Integer.parseInt(dadoAUX);
                            //System.out.println("Dose_HP10_cal:" + integralOSL_HP10);
                        }
                    } else {  // modo de leitura automática: "1"
                        integralOSL_HP10 += Integer.parseInt(dadoAUX);
                        //System.out.println("Dose_HP10_auto:" + integralOSL_HP10);
                    }
                }
                // Leitura 2: dados em tempo real hp007
                if (stringSerial.substring(4, 5).equals("B")) {
                    dadoAUX = stringSerial.substring(5, 14);

                    // modo de operação calibração: "2"
                    if (parametrosLeitura[3].equals("2")) {
                        if (flag_releitura) {
                            integralOSL_HP007_branco_cal += Integer.parseInt(dadoAUX);
                            //System.out.println("Branco_HP007_cal:" + integralOSL_HP007_branco_cal);
                        } else {
                            integralOSL_HP007 += Integer.parseInt(dadoAUX);
                            //System.out.println("Dose_HP007_cal:" + integralOSL_HP007);
                        }
                    } else {  // modo de leitura automática: "1"
                        integralOSL_HP007 += Integer.parseInt(dadoAUX);
                        //System.out.println("Dose_HP007_auto:" + integralOSL_HP007);
                    }
                }
                stringSerial = ""; // limpa o buffer serial para a proxima leitura
            }
        } catch (Exception e) {
            System.out.println("Falha na leitura em tempo real!");
            registrarErro("Real-time reading failure!");
            stringSerial = ""; // limpa o buffer serial para a proxima leitura
        }
    }

    public void dadosCompletos() {
        String datePot = "dd/MM/yyyy HH:mm:ss";
        String dataHora_pot = new SimpleDateFormat(datePot).format(new Date());

        String dateEn = "yyyy/MM/dd HH:mm:ss";
        String dataHora_en = new SimpleDateFormat(dateEn).format(new Date());

        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setDecimalSeparator('.');
        symbols.setGroupingSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0.000", symbols);

        String idDosimetroAUX = idDosimetro.getText();
        if (idDosimetroAUX.equals("")) {
            idDosimetroAUX = "null";     // erro leitura codigo de barras
        }

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        tabelaLeitura.setDefaultRenderer(String.class, centerRenderer);

        // modo de operação calibração: "2"
        if (parametrosLeitura[3].equals("2")) {
            //System.out.println("Modo de Operacao: " + parametrosLeitura[3]);
            int calHp10_AUX = (int) (area_linhaBaseHp10 * 1.2);
            int calHp007_AUX = (int) (area_linhaBaseHp007 * 1.2);

            // colocar os dados na tabela de Leitura
            tabelaLeitura.setValueAt(dataHora_pot, linhaTabela, 0);        // data
            tabelaLeitura.setValueAt(idDosimetroAUX, linhaTabela, 1);      // ID dosimetro

            if (flag_releitura) {
                tabelaLeitura.setValueAt(integralOSL_HP10_branco_cal, linhaTabela, 2);         // Hp10
                tabelaLeitura.setValueAt(integralOSL_HP007_branco_cal, linhaTabela, 3);         // Hp007

                // definir status dosimetro e salva os dados no BD conforme linha de base
                if ((integralOSL_HP10_branco_cal > calHp10_AUX) || (integralOSL_HP007_branco_cal > calHp007_AUX)) {
                    tabelaLeitura.setValueAt("Need to Erase", linhaTabela, 4);  // Status
                    System.out.println("Need to Erase - calibracao - branco");
                } else {
                    tabelaLeitura.setValueAt("Ready to Use", linhaTabela, 4);   // Status
                    System.out.println("Ready to Use - calibracao - branco");
                }
                set_dadosDosimetro(dataHora_en, idDosimetroAUX, integralOSL_HP10_branco_cal, integralOSL_HP007_branco_cal, "Ready to Use");
            } else {
                tabelaLeitura.setValueAt(integralOSL_HP10, linhaTabela, 2);         // Hp10
                tabelaLeitura.setValueAt(integralOSL_HP007, linhaTabela, 3);         // Hp007

                // definir status dosimetro e salva os dados no BD conforme linha de base
                if (integralOSL_HP10 > calHp10_AUX || integralOSL_HP007 > calHp007_AUX) {
                    tabelaLeitura.setValueAt("Need to Erase", linhaTabela, 4);  // Status
                    System.out.println("Need to Erase - calibracao - dose");
                } else {
                    tabelaLeitura.setValueAt("Ready to Use", linhaTabela, 4);   // Status
                    System.out.println("Ready to Use - calibracao - dose");
                }
            }
        } else {
            // modo de operação leitura: "1"
            double doseHp10 = calcularDoseHp10();
            double doseHp007 = calcularDoseHp007();

            int calHp10_AUX = (int) (area_linhaBaseHp10 * 1.2);
            int calHp007_AUX = (int) (area_linhaBaseHp007 * 1.2);

            // colocar os dados na tabela de Leitura
            tabelaLeitura.setValueAt(dataHora_pot, linhaTabela, 0);            // data
            tabelaLeitura.setValueAt(idDosimetroAUX, linhaTabela, 1);      // ID dosimetro

            tabelaLeitura.setValueAt(df.format(doseHp10).replace(',', '.'), linhaTabela, 2);         // Hp10
            //tabelaLeitura.setValueAt(integralOSL_HP10, linhaTabela, 2);         // Hp10 apenas area de 3s
            tabelaLeitura.setValueAt(df.format(doseHp007).replace(',', '.'), linhaTabela, 3);         // Hp007
            //tabelaLeitura.setValueAt(integralOSL_HP007, linhaTabela, 3);         // Hp007 apenas area de 3s

            // definir status dosimetro e salva os dados no BD conforme linha de base
            if ((integralOSL_HP10 > calHp10_AUX) || (integralOSL_HP007 > calHp007_AUX)) {
                tabelaLeitura.setValueAt("Need to Erase", linhaTabela, 4);  // Status
                System.out.println("Need to Erase - automatica");

                // salvar dose no banco de dados - tabela historico_dose
                set_dadosDosimetro(dataHora_en, idDosimetroAUX, integralOSL_HP10, integralOSL_HP007, "Need to Erase");
            } else {
                tabelaLeitura.setValueAt("Ready to Use", linhaTabela, 4);   // Status
                System.out.println("Ready to Use - automatica");

                // salvar branco no banco de dados - tabela historico_branco
                set_dadosDosimetro(dataHora_en, idDosimetroAUX, integralOSL_HP10, integralOSL_HP007, "Ready to Use");
            }

//            System.out.println(integralOSL_HP10 + " > " + calHp10_AUX);
//            System.out.println(integralOSL_HP007 + " > " + calHp007_AUX);
//            System.out.println(integralOSL_HP10 > calHp10_AUX || integralOSL_HP007 > calHp007_AUX);
//            System.out.println((integralOSL_HP10 > calHp10_AUX) || (integralOSL_HP007 > calHp007_AUX));
            integralOSL_HP10 = 0;
            integralOSL_HP007 = 0;
        }
        // -----------------
        // fim da leitura de um dosimetro
        if (sonsLeitura.getText().equals("ON")) {
            som.iniciarWav(success); // leitura ok
        }
        linhaTabela++;
    }

    public double calcularDoseHp10() {

        if (Integer.parseInt(bg_Hp10AUX) <= 0) {
            area_linhaBaseHp10 = 2000; // branco padrão
        } else {
            area_linhaBaseHp10 = Integer.parseInt(bg_Hp10AUX);
        }

        System.out.println("LB: " + area_linhaBaseHp10 + ",eccHp10:" + ecc_Hp10AUX + ",rcf:"
                + rcf_ReaderAUX + ",IntegralHp10: " + integralOSL_HP10);

        // calcular dose Hp10 
        double brancoHp10 = (area_linhaBaseHp10 * Double.valueOf(ecc_Hp10AUX) * Double.valueOf(rcf_ReaderAUX));
        double doseHp10 = (integralOSL_HP10 * Double.valueOf(ecc_Hp10AUX) * Double.valueOf(rcf_ReaderAUX)) - brancoHp10;
        if (doseHp10 < 0) {
            doseHp10 = 0.000;
        }

        return doseHp10;
    }

    public double calcularDoseHp007() {

        if (Integer.parseInt(bg_Hp007AUX) <= 0) {
            area_linhaBaseHp007 = 2000; // branco padrão
        } else {
            area_linhaBaseHp007 = Integer.parseInt(bg_Hp007AUX);
        }

        System.out.println("LB: " + area_linhaBaseHp10 + ",ecc Hp007:" + ecc_Hp10AUX + ",rcf:"
                + rcf_ReaderAUX + ",Area Hp007: " + integralOSL_HP10);

        // calcular dose Hp007
        double brancoHp007 = (area_linhaBaseHp007 * Double.valueOf(ecc_Hp007AUX) * Double.valueOf(rcf_ReaderAUX));
        double doseHp007 = (integralOSL_HP007 * Double.valueOf(ecc_Hp007AUX) * Double.valueOf(rcf_ReaderAUX)) - brancoHp007;
        if (doseHp007 < 0) {
            doseHp007 = 0.000;
        }

        return doseHp007;
    }

    public Object getValorUltimaLinha(JTable tabela, int coluna) {
        int ultimaLinha = tabela.getRowCount() - 1;

        if (ultimaLinha >= 0 && coluna >= 0 && coluna < tabela.getColumnCount()) {
            return tabela.getValueAt(ultimaLinha, coluna);
        } else {
            return null; // Linha ou coluna inválida
        }
    }

    public Object getValorPenultimaLinha(JTable tabela, int coluna) {
        int penultimaLinha = tabela.getRowCount() - 2;

        if (penultimaLinha >= 0 && coluna >= 0 && coluna < tabela.getColumnCount()) {
            return tabela.getValueAt(penultimaLinha, coluna);
        } else {
            return null; // Linha ou coluna inválida
        }
    }

    public void thread_GifTorre() {
        threadTorre = new Timer();
        //-----------------------
        threadTorre.scheduleAtFixedRate(new TimerTask() {
            int contador = 10;

            public void run() {
                if (contador >= 0) {
                    iconeTorre.setIcon(new javax.swing.ImageIcon(imageName + contador + ".png"));
                    contador--;
                } else {
                    iconeTorre.setIcon(new javax.swing.ImageIcon(imageName + 60 + ".png"));
                    contador = 10;
                }
            }
        }, delayTorre, tempoTorre);
        //-----------------------
    }

    public void get_Parametros() {
        String caminhoRelativoArqParametros = "C:/OSLMeter3001A_V3.0/"
                + "perfil/parametros.txt";

        String modoOperacaoAUX = "";
        String ganhoPMTAUX = "";
        String tempoLeituraAUX = "";
        String potenciaLEDleituraAUX = "";
        String tempoZeramentoAUX = "";
        String potenciaLEDzeramentoAUX = "";

        FileReader arqParametros;
        int y = 0;
        try {
            arqParametros = new FileReader(caminhoRelativoArqParametros);
            BufferedReader lerArq = new BufferedReader(arqParametros);
            String linhaLeitura = "";
            do {
                linhaLeitura = lerArq.readLine();
                if (linhaLeitura != null) {
                    parametrosLeitura[y] = linhaLeitura;
                    //System.out.printf("%s\n", parametrosLeitura[y]);
                    y++;
                }
            } while (linhaLeitura != null);

            arqParametros.close();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Failed to open Parameters file!",
                    "System Message", JOptionPane.ERROR_MESSAGE);
        }

        // "#S1%M3G3L03000P4Z06000Q3&"  novo formato- 26/06/25
        // formatar modo de operacao
        modoOperacaoAUX = "M" + parametrosLeitura[3];

        // formatar ganho da PMT
        ganhoPMTAUX = "G" + parametrosLeitura[4];

        // formatar tempo de leitura
        if (Integer.parseInt(parametrosLeitura[5]) > 0 && Integer.parseInt(parametrosLeitura[5]) < 10) {
            tempoLeituraAUX = "L0000" + parametrosLeitura[5];
        } else if (Integer.parseInt(parametrosLeitura[5]) >= 10 && Integer.parseInt(parametrosLeitura[5]) < 100) {
            tempoLeituraAUX = "L000" + parametrosLeitura[5];
        } else if (Integer.parseInt(parametrosLeitura[5]) >= 100 && Integer.parseInt(parametrosLeitura[5]) < 1000) {
            tempoLeituraAUX = "L00" + parametrosLeitura[5];
        } else if (Integer.parseInt(parametrosLeitura[5]) >= 1000 && Integer.parseInt(parametrosLeitura[5]) < 10000) {
            tempoLeituraAUX = "L0" + parametrosLeitura[5];
        } else if (Integer.parseInt(parametrosLeitura[5]) >= 10000 && Integer.parseInt(parametrosLeitura[5]) < 100000) {
            tempoLeituraAUX = "L" + parametrosLeitura[5];
        }

        // formatar potencia do LED leitura
        potenciaLEDleituraAUX = "P" + parametrosLeitura[6];

        // formatar tempo de apagamento
        if (Integer.parseInt(parametrosLeitura[7]) > 0 && Integer.parseInt(parametrosLeitura[7]) < 10) {
            tempoZeramentoAUX = "Z0000" + parametrosLeitura[7];
        } else if (Integer.parseInt(parametrosLeitura[7]) >= 10 && Integer.parseInt(parametrosLeitura[7]) < 100) {
            tempoZeramentoAUX = "Z000" + parametrosLeitura[7];
        } else if (Integer.parseInt(parametrosLeitura[7]) >= 100 && Integer.parseInt(parametrosLeitura[7]) < 1000) {
            tempoZeramentoAUX = "Z00" + parametrosLeitura[7];
        } else if (Integer.parseInt(parametrosLeitura[7]) >= 1000 && Integer.parseInt(parametrosLeitura[7]) < 10000) {
            tempoZeramentoAUX = "Z0" + parametrosLeitura[7];
        } else if (Integer.parseInt(parametrosLeitura[7]) >= 10000 && Integer.parseInt(parametrosLeitura[7]) < 100000) {
            tempoZeramentoAUX = "Z" + parametrosLeitura[7];
        }

        // formatar potencia do LED zeramento
        potenciaLEDzeramentoAUX = "Q" + parametrosLeitura[8];

        // enviar todos os parametros ao controlador 
        habilitarEscrita();
        delay_ms(1000);
        // "#S1%M1G3L03000P4Z06000Q3&"  novo formato- 26/06/25

        enviarUmaString("#S1%" + modoOperacaoAUX + ganhoPMTAUX + tempoLeituraAUX + potenciaLEDleituraAUX
                + tempoZeramentoAUX + potenciaLEDzeramentoAUX + "&");
        //--------------
        System.out.println("#S1%" + modoOperacaoAUX + ganhoPMTAUX + tempoLeituraAUX + potenciaLEDleituraAUX
                + tempoZeramentoAUX + potenciaLEDzeramentoAUX + "&");

    }

    public void relatorioPDF() {
        String nomeRelatorio = JOptionPane.showInputDialog(null, "What's the name of the file?",
                "System message", JOptionPane.QUESTION_MESSAGE);

        if (nomeRelatorio != null) {
            if (!nomeRelatorio.equals("")) {
                // definir emissao de relatorio 
                SimpleDateFormat sdfMes = new SimpleDateFormat("MMMMM", new Locale("en", "US")); // "pt", "BR" colocar mes por extenso
                SimpleDateFormat sdfAno = new SimpleDateFormat("yyyy");
                Date dataSimples = new Date();
                String mesAtual = sdfMes.format(dataSimples);
                String anoAtual = sdfAno.format(dataSimples);
                SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
                Date dataCompleta = new Date();
                String dataEmissao = fmt.format(dataCompleta);

                // colocar estas informacoes no relatorio
                String[] cabecalhoTabela = new String[]{"Time", "Dosimeter", "Hp(10)", "Hp(0.07)", "Status"};
                String numeroRelatorio = nomeRelatorio;
                String tipoEnsaio = "Personal Equivalent Dose Hp(d)";
                String responsavelTecnico = "Charles Nilton do Prado Oliveira";

                // colocar margens do relatorio 
                float left = 50;
                float right = 50;
                float top = 50;
                float bottom = 50;

                // salvar dados
                fileChooser.setDialogTitle("Salve");
                fileChooser.setSelectedFile(new File(nomeRelatorio)); // preenchido com nome do Arquivo!

                int res = fileChooser.showSaveDialog(this);
                if (res == JFileChooser.APPROVE_OPTION) {
                    File arq = fileChooser.getSelectedFile();
                    try {
                        try {
                            // definir documento tamanho A4 com margens predefinidas
                            Document documento = new Document(PageSize.A4, left, right, top, bottom);
//                            String arquivoPDF = "C:/OSLMeter3001A_V3.0/relatorios/"   // caminho fixo
//                                    + nomeRelatorio + ".pdf";                       
                            String arquivoPDF = arq.getPath() + ".pdf"; // caminho variavel

                            String caminhoImagem = "C:/OSLMeter3001A_V3.0/logoRAD/"
                                    + "logoRADinstruments.png";
                            String comando = "cmd.exe /c";
                            //------------------------------------------------------------------------
                            String paragrafo1 = "Report Name: " + numeroRelatorio + ".\n"
                                    + "Type of Test: " + tipoEnsaio + ".";
                            //------------------------------------------------------------------------
                            String paragrafo2 = "Report Issue Date: " + dataEmissao + ".";
                            //------------------------------------------------------------------------
                            String paragrafo3 = ""
                                    + "LEGEND: Erase Date = OSL monitoring start date (BG: internal control, used to"
                                    + "monitor changes in the baseline); DOSE = dose value during the dosimeter's period of use.\n"
                                    + "2 - The method used for whole-body dosimetry is Optically Stimulated Luminescence (OSL)"
                                    + "according to the internal procedure.\n"
                                    + "3 - The expanded uncertainty of a test is less than (-0.75Hp + 0.5)100% for Hp <= 0.4mSv and "
                                    + "less than 20% for Hp > 0.4mSv (k = 2.00) and 95.45% coverage.\n"
                                    + "4 - The scope of the test consists of evaluating the Individual Dose Equivalent for X-ray or gamma radiation with energies "
                                    + "24keV <= E <= 1225keV and 0.10mSv <= Hp <= 2.0Sv.\n"
                                    + "OBSERVATIONS:\n"
                                    + "null: Error reading barcode or no data available.";
                            //------------------------------------------------------------------------
                            String paragrafo4 = responsavelTecnico + ".\n"
                                    + "Responsible";
                            //------------------------------------------------------------------------
                            try {
                                // usar template do relatorio de doses de radiacao
                                // --------------------------------------------------------------------------------------------
                                // linha em branco
                                Paragraph pulaLinha = new Paragraph("\n", FontFactory.getFont(FontFactory.COURIER, 12));
                                pulaLinha.setAlignment(Element.ALIGN_JUSTIFIED);
                                // --------------------------------------------------------------------------------------------
                                // fazer o apontamento para o arquivo de destino
                                PdfWriter.getInstance(documento, new FileOutputStream(arquivoPDF));
                                // realizar a abertura do arquivo para escrita
                                documento.open();
                                // --------------------------------------------------------------------------------------------
                                Image figura = Image.getInstance(caminhoImagem);
                                figura.scaleAbsolute(170, 36);
                                figura.setAlignment(Element.ALIGN_LEFT);
                                documento.add(figura);
                                // --------------------------------------------------------------------------------------------
                                Paragraph pCertificado = new Paragraph(new Phrase(9F, "RAD INSTRUMENTS LTDA, CNPJ: 44.061.487/0001-98.",
                                        FontFactory.getFont(FontFactory.HELVETICA, 7F)));
                                pCertificado.setAlignment(Element.ALIGN_LEFT);
                                documento.add(pCertificado);
                                documento.add(pulaLinha);
                                // --------------------------------------------------------------------------------------------
                                Paragraph pTitulo = new Paragraph(new Phrase(14F, "\nRADIATION DOSE REPORT\n" + mesAtual + " - " + anoAtual,
                                        FontFactory.getFont(FontFactory.HELVETICA, 14F)));
                                pTitulo.setAlignment(Element.ALIGN_CENTER);
                                // escrever o titulo no arquivo
                                documento.add(pTitulo);
                                documento.add(pulaLinha);
                                // --------------------------------------------------------------------------------------------
                                // adicionar um parágrafo com fonte diferente ao arquivo
                                Paragraph texto2 = new Paragraph(paragrafo1, FontFactory.getFont(FontFactory.COURIER, 12));
                                texto2.setAlignment(Element.ALIGN_LEFT);
                                documento.add(texto2);
                                documento.add(pulaLinha);
                                // --------------------------------------------------------------------------------------------
                                // adicionar a data de emissao do relatorio
                                Paragraph texto3 = new Paragraph(paragrafo2, FontFactory.getFont(FontFactory.COURIER_BOLD, 9));
                                texto3.setAlignment(Element.ALIGN_RIGHT);
                                documento.add(texto3);
                                documento.add(pulaLinha);
                                // --------------------------------------------------------------------------------------------
                                // criar uma tabela com 5 colunas ...
                                float[] columnWidths = {12, 11, 10, 10, 11};
                                PdfPTable table = new PdfPTable(columnWidths);
                                table.setWidthPercentage(100);
                                table.getDefaultCell().setHorizontalAlignment(Element.ALIGN_CENTER);
                                table.getDefaultCell().setVerticalAlignment(Element.ALIGN_CENTER);
                                // colocar cabecalho da tabela
                                Font f1 = new Font(FontFamily.HELVETICA, 10, Font.BOLD, GrayColor.BLACK);
                                for (int i = 0; i < cabecalhoTabela.length; i++) {
                                    PdfPCell cell = new PdfPCell(new Phrase(cabecalhoTabela[i], f1));
                                    cell.setBackgroundColor(GrayColor.LIGHT_GRAY);
                                    cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                                    table.addCell(cell);
                                }
                                // -------------------------------------------------------------------------------------------- 
                                // -------------------------------------------------------------------------------------------- 
                                // pegar valores da JTable e colocar em uma matriz de String
                                int rowCount = tabelaLeitura.getRowCount();
                                int colCount = tabelaLeitura.getColumnCount();
                                String[][] leiturasDosimetros = new String[60][5];

                                for (int i = 0; i < rowCount; i++) {
                                    for (int j = 0; j < colCount; j++) {
                                        if (tabelaLeitura.getValueAt(i, j) != null) {
                                            leiturasDosimetros[i][j] = tabelaLeitura.getValueAt(i, j).toString();
                                        } else {
                                            break;
                                        }
                                    }
                                }

                                // -------------------------------------------------------------------------------------------- 
                                // -------------------------------------------------------------------------------------------- 
                                // preencher a tabela com os dados da matriz
                                Font f2 = new Font(FontFamily.HELVETICA, 9, Font.NORMAL, GrayColor.BLACK);
                                for (String[] row : leiturasDosimetros) {
                                    for (String cellData : row) {
                                        PdfPCell cell = new PdfPCell(new Paragraph(cellData, f2));
                                        cell.setBackgroundColor(GrayColor.WHITE);
                                        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                                        cell.setVerticalAlignment(Element.ALIGN_JUSTIFIED_ALL);
                                        table.addCell(cell);
                                    }
                                }
                                // -------------------------------------------------------------------------------------------- 
                                // inserir a tabela no documento
                                documento.add(table);
                                documento.add(pulaLinha);
                                // --------------------------------------------------------------------------------------------
                                // adicionar linha
                                Paragraph linha1 = new Paragraph("_______________________________________________________________"
                                        + "_____", FontFactory.getFont(FontFactory.COURIER, 12));
                                linha1.setAlignment(Element.ALIGN_CENTER);
                                documento.add(linha1);
                                // --------------------------------------------------------------------------------------------
                                // adicionar um parágrafo com fonte diferente ao arquivo
                                Paragraph texto4 = new Paragraph(paragrafo3, FontFactory.getFont(FontFactory.COURIER_BOLD, 9));
                                texto4.setAlignment(Element.ALIGN_JUSTIFIED);
                                documento.add(texto4);
                                // --------------------------------------------------------------------------------------------
                                // adicionar responsavel tecnico ao relatorio
                                Paragraph texto5 = new Paragraph(paragrafo4, FontFactory.getFont(FontFactory.COURIER_BOLD, 8));
                                texto5.setAlignment(Element.ALIGN_RIGHT);
                                documento.add(texto5);
                                // --------------------------------------------------------------------------------------------
                                // adicionar linha
                                Paragraph linha2 = new Paragraph("_______________________________________________________________"
                                        + "_____", FontFactory.getFont(FontFactory.COURIER, 12));
                                linha2.setAlignment(Element.ALIGN_CENTER);
                                documento.add(linha2);
                                // --------------------------------------------------------------------------------------------
                                Font fonteEndereco = new Font(Font.FontFamily.HELVETICA, 8, Font.BOLD, BaseColor.BLACK);
                                Font fonteDeLink = new Font(Font.FontFamily.HELVETICA, 10, Font.BOLD, BaseColor.BLUE);
                                Paragraph pEndereco = new Paragraph(new Phrase(14F, "Department of Nuclear Energy DEN/UFPE\n"
                                        + "Prof. Luiz Freire Avenue, 1000 - University City - CEP: 50.740-545, Recife - PE, Brazil\n"
                                        + "Phone(s): +55 (81) 9.8172-5838, +55 (81) 9.9999-9527 [Whatsapp]", fonteEndereco));
                                pEndereco.setAlignment(Element.ALIGN_CENTER);
                                documento.add(pEndereco);
                                Paragraph pUrl = new Paragraph(new Phrase(14F, "e-mail: " + "radinstrumentos@gmail.com", fonteDeLink));
                                pUrl.setAlignment(Element.ALIGN_CENTER);
                                documento.add(pUrl);
                                // --------------------------------------------------------------------------------------------
                            } catch (DocumentException de) {
                                System.err.println(de.getMessage());
                            } catch (IOException ioe) {
                                System.err.println(ioe.getMessage());
                            } finally {
                                // fechar o arquivo após a escrita da mensagem
                                documento.close();
                            }
                            // abrir o relatorio no formato PDF
                            Process pro;
                            pro = Runtime.getRuntime().exec(comando + arquivoPDF);
                            // esperar ate fechar o PDF e encerrar o software principal
                            //pro.waitFor();
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                        JOptionPane.showMessageDialog(null, new JLabel("Successfully save data!", JLabel.CENTER),
                                "System message", JOptionPane.CLOSED_OPTION);
                    } catch (Exception ioe) {
                        JOptionPane.showMessageDialog(null, new JLabel("Failed to create file!", JLabel.CENTER),
                                "System message", JOptionPane.PLAIN_MESSAGE);
                    }
                }
            } else {
                JOptionPane.showMessageDialog(null, "Write name of report!");
            }
        }
    }

    public void comandoStart() {

        mostrarMensagemAutoFechamento("<html><div style='text-align: left;'>Do not switch tabs! <br>"
                + "You must leave this tab open to read the dosimeters</div></html>",
                "System Warning", 2000, JOptionPane.INFORMATION_MESSAGE);

        botao_conectar.setEnabled(false);
        botao_desconectar.setEnabled(false);

        botao_iniciar.setEnabled(false);
        botao_parar.setEnabled(true);
        quadroInicial.setVisible(false);
        idDosimetro.requestFocus();
        numCiclos = 0;
    }

    public void comandoStop() {
        botao_conectar.setEnabled(false);
        botao_desconectar.setEnabled(false);
        botao_iniciar.setEnabled(false);
        botao_parar.setEnabled(false);

        tituloLeitura.setText("Reading Stop");
        statusLeitura.setText("Cycle Ending ...");
        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "pontoOrigem_32x32" + ".png"));

        statusLeitura.setVisible(false);
        statusStop.setVisible(true);
        statusStop.setIcon(new javax.swing.ImageIcon(iconeLeitura + "warning_32x32" + ".png"));

        idDosimetro.requestFocus();
    }

    public void mostrarMensagemAutoFechamento(String mensagem, String titulo, int delayMs, int tipoIcone) {
        JLabel label = new JLabel(mensagem, JLabel.LEFT); // Texto a esquerda

        JOptionPane optionPane = new JOptionPane(
                label,
                tipoIcone // Pode ser: ERROR_MESSAGE, INFORMATION_MESSAGE, WARNING_MESSAGE, etc.
        );

        JDialog dialog = optionPane.createDialog(titulo);
        dialog.setModal(false); // não bloqueia execução
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setVisible(true);

        new Timer().schedule(new TimerTask() {
            @Override
            public void run() {
                dialog.dispose();
            }
        }, delayMs);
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
            registrarErro("Failed to save communication parameters");
        }
    }

    public void registrarErro(String mensagemErro) {
        try {
            LocalDateTime agora = LocalDateTime.now();

            DateTimeFormatter anoFmt = DateTimeFormatter.ofPattern("yyyy");
            DateTimeFormatter mesFmt = DateTimeFormatter.ofPattern("MMMM", new Locale("pt", "BR"));
            DateTimeFormatter diaFmt = DateTimeFormatter.ofPattern("dd");
            DateTimeFormatter dataHoraFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

            String ano = agora.format(anoFmt);
            String mes = agora.format(mesFmt);
            mes = mes.substring(0, 1).toUpperCase() + mes.substring(1).toLowerCase();
            String dia = agora.format(diaFmt);
            String dataHora = agora.format(dataHoraFmt);

            String dirPath = ROOT_LOG_PATH + "/" + ano + "/" + mes + "/" + dia;
            Files.createDirectories(Paths.get(dirPath));

            String logFilePath = dirPath + "/log_serial.txt";
            File logFile = new File(logFilePath);

            if (!logFile.exists()) {
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(logFile, true))) {
                    writer.write(String.format(HEADER, logFilePath));
                }
            }

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(logFile, true))) {
                writer.write(String.format("%-20s|   %s%n", dataHora, mensagemErro));
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    void delay_ms(int tempo) {
        try {
            Thread.sleep(tempo);
        } catch (InterruptedException ex) {
            System.out.println("Delay error from Thread!");
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel2 = new javax.swing.JPanel();
        botao_desconectar = new javax.swing.JButton();
        botao_parar = new javax.swing.JButton();
        jLabel4 = new javax.swing.JLabel();
        botao_conectar = new javax.swing.JButton();
        botao_iniciar = new javax.swing.JButton();
        botao_relatorioDose = new javax.swing.JButton();
        modoZerador = new javax.swing.JCheckBox();
        painelDesktop = new javax.swing.JDesktopPane();
        painelMensagens = new javax.swing.JPanel();
        iconeTorre = new javax.swing.JLabel();
        tituloLeitura = new javax.swing.JLabel();
        statusLeitura = new javax.swing.JLabel();
        numDosimetros = new javax.swing.JLabel();
        dadosLeitura = new javax.swing.JLabel();
        idDosimetro = new javax.swing.JTextField();
        leitura_Hp = new javax.swing.JLabel();
        statusStop = new javax.swing.JLabel();
        painelDados = new javax.swing.JPanel();
        jScrollPane2 = new javax.swing.JScrollPane();
        tabelaLeitura = new javax.swing.JTable();
        jPanel3 = new javax.swing.JPanel();
        limparTabelaLeitura = new javax.swing.JButton();
        sonsLeitura = new javax.swing.JLabel();
        tituloDados = new javax.swing.JLabel();
        jMenuBar1 = new javax.swing.JMenuBar();
        jMenu1 = new javax.swing.JMenu();
        opcaoTestar = new javax.swing.JMenuItem();
        opcaoConfigurar = new javax.swing.JMenuItem();
        jSeparator1 = new javax.swing.JPopupMenu.Separator();
        opcaoSair = new javax.swing.JMenuItem();
        jMenu2 = new javax.swing.JMenu();
        pesquisarResultados = new javax.swing.JMenuItem();
        jMenu5 = new javax.swing.JMenu();
        loginAdmin = new javax.swing.JMenuItem();
        jMenu3 = new javax.swing.JMenu();
        jMenuItem5 = new javax.swing.JMenuItem();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("OSLMeter 3001A V3.0");
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
        });

        jPanel2.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        botao_desconectar.setText("Disconnect");
        botao_desconectar.setToolTipText("Disconnect System");
        botao_desconectar.setEnabled(false);
        botao_desconectar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_desconectarActionPerformed(evt);
            }
        });

        botao_parar.setText("Stop");
        botao_parar.setToolTipText("Stop Process");
        botao_parar.setEnabled(false);
        botao_parar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_pararActionPerformed(evt);
            }
        });

        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/OSLmeter_200x77.png"))); // NOI18N

        botao_conectar.setText("Connect");
        botao_conectar.setToolTipText("Connect System");
        botao_conectar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_conectarActionPerformed(evt);
            }
        });

        botao_iniciar.setText("Start");
        botao_iniciar.setToolTipText("Start Process");
        botao_iniciar.setEnabled(false);
        botao_iniciar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_iniciarActionPerformed(evt);
            }
        });

        botao_relatorioDose.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/PDF27x27.png"))); // NOI18N
        botao_relatorioDose.setText("Report");
        botao_relatorioDose.setToolTipText("View Report");
        botao_relatorioDose.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_relatorioDoseActionPerformed(evt);
            }
        });

        modoZerador.setText("Eraser");
        modoZerador.setToolTipText("Select Erase Mode ");
        modoZerador.setEnabled(false);

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(22, 22, 22)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(modoZerador)
                    .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                        .addComponent(jLabel4, javax.swing.GroupLayout.DEFAULT_SIZE, 205, Short.MAX_VALUE)
                        .addComponent(botao_iniciar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(botao_conectar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(botao_parar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(botao_relatorioDose, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(botao_desconectar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap(22, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(81, 81, 81)
                .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 87, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(50, 50, 50)
                .addComponent(botao_conectar, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(botao_desconectar, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(81, 81, 81)
                .addComponent(botao_iniciar, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(botao_parar, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(modoZerador)
                .addGap(51, 51, 51)
                .addComponent(botao_relatorioDose, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        painelDesktop.setBorder(null);

        painelMensagens.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        iconeTorre.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        iconeTorre.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Gifs/png/60.png"))); // NOI18N
        iconeTorre.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);

        tituloLeitura.setFont(new java.awt.Font("Calibri Light", 1, 24)); // NOI18N
        tituloLeitura.setText("Read Dosimeter");

        statusLeitura.setFont(new java.awt.Font("Calibri Light", 1, 18)); // NOI18N
        statusLeitura.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/getInfo_32x32.png"))); // NOI18N
        statusLeitura.setText("Stand by.");

        numDosimetros.setFont(new java.awt.Font("Calibri Light", 1, 18)); // NOI18N
        numDosimetros.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        numDosimetros.setText("ID:");

        dadosLeitura.setFont(new java.awt.Font("sansserif", 1, 36)); // NOI18N
        dadosLeitura.setForeground(new java.awt.Color(0, 0, 204));
        dadosLeitura.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        dadosLeitura.setText("...");

        idDosimetro.setBackground(new java.awt.Color(224, 224, 224));
        idDosimetro.setColumns(15);
        idDosimetro.setFont(new java.awt.Font("Arial", 1, 24)); // NOI18N
        idDosimetro.setToolTipText("Dosimeter Barcode");
        idDosimetro.setBorder(null);
        idDosimetro.setOpaque(true);
        idDosimetro.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                idDosimetroActionPerformed(evt);
            }
        });

        leitura_Hp.setFont(new java.awt.Font("Dialog", 1, 18)); // NOI18N
        leitura_Hp.setForeground(new java.awt.Color(0, 0, 204));
        leitura_Hp.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        leitura_Hp.setText("Hp(10) mSv");

        statusStop.setFont(new java.awt.Font("Calibri Light", 1, 18)); // NOI18N
        statusStop.setForeground(new java.awt.Color(255, 0, 51));
        statusStop.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/warning_32x32.png"))); // NOI18N
        statusStop.setText("Wait for Cycle End !");

        javax.swing.GroupLayout painelMensagensLayout = new javax.swing.GroupLayout(painelMensagens);
        painelMensagens.setLayout(painelMensagensLayout);
        painelMensagensLayout.setHorizontalGroup(
            painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(painelMensagensLayout.createSequentialGroup()
                .addGap(13, 13, 13)
                .addComponent(numDosimetros)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(idDosimetro, javax.swing.GroupLayout.PREFERRED_SIZE, 142, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(iconeTorre, javax.swing.GroupLayout.PREFERRED_SIZE, 169, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(painelMensagensLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(tituloLeitura, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(leitura_Hp, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(dadosLeitura, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(statusLeitura, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
            .addGroup(painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(painelMensagensLayout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(statusStop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addContainerGap()))
        );
        painelMensagensLayout.setVerticalGroup(
            painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(painelMensagensLayout.createSequentialGroup()
                .addGap(24, 24, 24)
                .addComponent(tituloLeitura)
                .addGroup(painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(painelMensagensLayout.createSequentialGroup()
                        .addGap(94, 94, 94)
                        .addGroup(painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(numDosimetros, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(idDosimetro)))
                    .addGroup(javax.swing.GroupLayout.Alignment.CENTER, painelMensagensLayout.createSequentialGroup()
                        .addGap(18, 18, 18)
                        .addComponent(iconeTorre, javax.swing.GroupLayout.PREFERRED_SIZE, 231, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(36, 36, 36)
                .addComponent(leitura_Hp)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(dadosLeitura)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(statusLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 191, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
            .addGroup(painelMensagensLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, painelMensagensLayout.createSequentialGroup()
                    .addContainerGap(434, Short.MAX_VALUE)
                    .addComponent(statusStop, javax.swing.GroupLayout.PREFERRED_SIZE, 193, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGap(10, 10, 10)))
        );

        painelDados.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        painelDados.setPreferredSize(new java.awt.Dimension(625, 4));

        tabelaLeitura.setAutoCreateRowSorter(true);
        tabelaLeitura.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 204), 3));
        tabelaLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tabelaLeitura.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null}
            },
            new String [] {
                "Time", "Dosimeter", "Hp(10) mSv", "Hp(0.07) mSv", "Status"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tabelaLeitura.setToolTipText("Personal Dose");
        tabelaLeitura.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tabelaLeituraMouseClicked(evt);
            }
        });
        jScrollPane2.setViewportView(tabelaLeitura);

        jPanel3.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        limparTabelaLeitura.setText("Clear");
        limparTabelaLeitura.setToolTipText("Clear the table");
        limparTabelaLeitura.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                limparTabelaLeituraActionPerformed(evt);
            }
        });

        sonsLeitura.setFont(new java.awt.Font("sansserif", 1, 14)); // NOI18N
        sonsLeitura.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/speakerON_24x24.png"))); // NOI18N
        sonsLeitura.setText("ON");
        sonsLeitura.setToolTipText("Sound Alarm");
        sonsLeitura.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                sonsLeituraMouseClicked(evt);
            }
        });

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel3Layout.createSequentialGroup()
                .addGap(32, 32, 32)
                .addComponent(sonsLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(limparTabelaLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 112, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(19, 19, 19))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(sonsLeitura, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(limparTabelaLeitura))
                .addContainerGap())
        );

        tituloDados.setFont(new java.awt.Font("Calibri Light", 1, 18)); // NOI18N
        tituloDados.setText("Quick Result View (most recent results)");

        javax.swing.GroupLayout painelDadosLayout = new javax.swing.GroupLayout(painelDados);
        painelDados.setLayout(painelDadosLayout);
        painelDadosLayout.setHorizontalGroup(
            painelDadosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, painelDadosLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(painelDadosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 647, Short.MAX_VALUE)
                    .addComponent(tituloDados, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        painelDadosLayout.setVerticalGroup(
            painelDadosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(painelDadosLayout.createSequentialGroup()
                .addGap(24, 24, 24)
                .addComponent(tituloDados)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 507, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(15, Short.MAX_VALUE))
        );

        painelDesktop.setLayer(painelMensagens, javax.swing.JLayeredPane.DEFAULT_LAYER);
        painelDesktop.setLayer(painelDados, javax.swing.JLayeredPane.DEFAULT_LAYER);

        javax.swing.GroupLayout painelDesktopLayout = new javax.swing.GroupLayout(painelDesktop);
        painelDesktop.setLayout(painelDesktopLayout);
        painelDesktopLayout.setHorizontalGroup(
            painelDesktopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(painelDesktopLayout.createSequentialGroup()
                .addComponent(painelMensagens, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(painelDados, javax.swing.GroupLayout.DEFAULT_SIZE, 663, Short.MAX_VALUE)
                .addContainerGap())
        );
        painelDesktopLayout.setVerticalGroup(
            painelDesktopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(painelMensagens, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(painelDesktopLayout.createSequentialGroup()
                .addComponent(painelDados, javax.swing.GroupLayout.PREFERRED_SIZE, 641, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );

        jMenu1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/engrenagem_30x30.png"))); // NOI18N
        jMenu1.setText("Options");
        jMenu1.setFont(new java.awt.Font("sansserif", 1, 14)); // NOI18N

        opcaoTestar.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_T, java.awt.event.InputEvent.ALT_MASK));
        opcaoTestar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/autoteste_22X22.png"))); // NOI18N
        opcaoTestar.setText("Self-Test");
        opcaoTestar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                opcaoTestarActionPerformed(evt);
            }
        });
        jMenu1.add(opcaoTestar);

        opcaoConfigurar.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_S, java.awt.event.InputEvent.ALT_MASK));
        opcaoConfigurar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/painel_22X22.png"))); // NOI18N
        opcaoConfigurar.setText("Settings");
        opcaoConfigurar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                opcaoConfigurarActionPerformed(evt);
            }
        });
        jMenu1.add(opcaoConfigurar);
        jMenu1.add(jSeparator1);

        opcaoSair.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F4, java.awt.event.InputEvent.ALT_MASK));
        opcaoSair.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/cancelar20x20.png"))); // NOI18N
        opcaoSair.setText("Exit");
        opcaoSair.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                opcaoSairActionPerformed(evt);
            }
        });
        jMenu1.add(opcaoSair);

        jMenuBar1.add(jMenu1);

        jMenu2.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/resultado_30x30.png"))); // NOI18N
        jMenu2.setText("Database");
        jMenu2.setFont(new java.awt.Font("sansserif", 1, 14)); // NOI18N

        pesquisarResultados.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_H, java.awt.event.InputEvent.ALT_MASK));
        pesquisarResultados.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/doseMeter_22x22.png"))); // NOI18N
        pesquisarResultados.setText("Dose History");
        pesquisarResultados.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                pesquisarResultadosActionPerformed(evt);
            }
        });
        jMenu2.add(pesquisarResultados);

        jMenuBar1.add(jMenu2);

        jMenu5.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/manutencao_30x30.png"))); // NOI18N
        jMenu5.setText("Maintenance");
        jMenu5.setFont(new java.awt.Font("sansserif", 1, 14)); // NOI18N

        loginAdmin.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_L, java.awt.event.InputEvent.ALT_MASK));
        loginAdmin.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/login_22X22.png"))); // NOI18N
        loginAdmin.setText("Login Admin");
        loginAdmin.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                loginAdminActionPerformed(evt);
            }
        });
        jMenu5.add(loginAdmin);

        jMenuBar1.add(jMenu5);

        jMenu3.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/ajuda_30x30.png"))); // NOI18N
        jMenu3.setText("Help");
        jMenu3.setFont(new java.awt.Font("sansserif", 1, 14)); // NOI18N

        jMenuItem5.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_A, java.awt.event.InputEvent.ALT_MASK));
        jMenuItem5.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/informacao_22X22.png"))); // NOI18N
        jMenuItem5.setText("About OSLMeter");
        jMenuItem5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenuItem5ActionPerformed(evt);
            }
        });
        jMenu3.add(jMenuItem5);

        jMenuBar1.add(jMenu3);

        setJMenuBar(jMenuBar1);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(painelDesktop)
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(painelDesktop)
                    .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(14, Short.MAX_VALUE))
        );

        setSize(new java.awt.Dimension(1331, 731));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void jMenuItem5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem5ActionPerformed
        if (telaSobre == null) {
            telaSobre = new TelaSobre();
        } else {
            telaSobre.setVisible(true);
        }

//        try {
//            // caminho do arquivo de saída e arquivo entrada compactado
//            Compactador.compactarParaZip("C:/OSLMeter3001A_V3.0/logs/zipado.zip",
//                    "C:/OSLMeter3001A_V3.0/logs/zipando.txt");
//
//        } catch (IOException e) {
//            System.out.println(e.getMessage());
//        }
//        
    }//GEN-LAST:event_jMenuItem5ActionPerformed

    private void botao_conectarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_conectarActionPerformed
        getPortaCOM();
        baudrate = Integer.parseInt("115200");
        obterIdDaPorta();
        abrirPorta();
        flagConexao = true;
        get_Parametros();
        habilitarEscrita();

//        delay_ms(1500);
//        enviarUmaString("#S1%M3G3L03000P4Z06000Q3&"); // modo apenas para remoção dosimetros 
        delay_ms(100);
        enviarUmaString("#S1%C1001&"); // comando habilitar botao start
        delay_ms(100);
        habilitarLeitura();
        lerDados();

        botao_conectar.setEnabled(false);
        botao_desconectar.setEnabled(true);
        botao_iniciar.setEnabled(false);
        botao_parar.setEnabled(false);

        // verifica se está no modo calibração
        if (parametrosLeitura[3].equals("2")) {
            modoZerador.setSelected(false);
            modoZerador.setEnabled(false);
        } else {
            modoZerador.setEnabled(true);
        }

        botao_conectar.setToolTipText("Connect System");
        JOptionPane.showMessageDialog(null, new JLabel("Connected! Please wait while the system initializes.", JLabel.CENTER),
                "System Warning", JOptionPane.PLAIN_MESSAGE);

        mostrarMensagemAutoFechamento("Click on the Start Button", "System Warning", 2000, JOptionPane.INFORMATION_MESSAGE);

        idDosimetro.requestFocus();
    }//GEN-LAST:event_botao_conectarActionPerformed

    private void botao_iniciarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_iniciarActionPerformed
        JOptionPane.showMessageDialog(
                null,
                new JLabel("<html><div style='text-align: left;'>Do not switch tabs! <br>"
                        + "You must leave this tab open to read the dosimeters</div></html>", JLabel.LEFT),
                "System Warning", JOptionPane.INFORMATION_MESSAGE
        );

        if (modoZerador.isSelected()) {
            int resposta = JOptionPane.showConfirmDialog(
                    null,
                    "Do you want to solely erase the dosimeters?",
                    "Confirmation",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );
            if (resposta == JOptionPane.YES_OPTION) {
                habilitarEscrita();
                delay_ms(1500);
                enviarUmaString("#S1%C1011&"); // modo zeramneto 
                delay_ms(100);
            } else if (resposta == JOptionPane.NO_OPTION) {
                habilitarEscrita();
                delay_ms(1500);
                enviarUmaString("#S1%C0001&"); // modo leitura 
                delay_ms(100);
                modoZerador.setSelected(false);
            }
        } else {
            habilitarEscrita();
            delay_ms(1500);
            enviarUmaString("#S1%C0001&"); // modo leitura 
            delay_ms(100);
        }

        botao_conectar.setEnabled(false);
        botao_desconectar.setEnabled(false);
        botao_iniciar.setEnabled(false);
        botao_parar.setEnabled(true);
        modoZerador.setEnabled(false);
        quadroInicial.setVisible(false);
        idDosimetro.requestFocus();
        numCiclos = 0;

        // verifica se está no modo calibração
        if (parametrosLeitura[3].equals("2")) {
            leitura_Hp.setText("CALIBRATING");
        } else {
            leitura_Hp.setText("Hp(10) mSv");
        }
    }//GEN-LAST:event_botao_iniciarActionPerformed

    private void botao_relatorioDoseActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_relatorioDoseActionPerformed
        idDosimetro.requestFocus();
        relatorioPDF();
        idDosimetro.requestFocus();
        //--------------------
    }//GEN-LAST:event_botao_relatorioDoseActionPerformed

    private void botao_desconectarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_desconectarActionPerformed
        habilitarEscrita();
        delay_ms(1500);
        enviarUmaString("#S1%C1010&"); // comando desabilitar botao start
        delay_ms(100);
        flagConexao = false;
        fecharCom();
        botao_conectar.setEnabled(true);
        botao_desconectar.setEnabled(false);
        botao_iniciar.setEnabled(false);
        botao_parar.setEnabled(false);
        modoZerador.setEnabled(false);
        modoZerador.setSelected(false);

        JOptionPane.showMessageDialog(null, new JLabel("System disconnected!", JLabel.CENTER),
                "System Warning", JOptionPane.PLAIN_MESSAGE);

        quadroInicial.setVisible(true);
        idDosimetro.requestFocus();
    }//GEN-LAST:event_botao_desconectarActionPerformed

    private void botao_pararActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_pararActionPerformed
        habilitarEscrita();
        delay_ms(1500);
        enviarUmaString("#S1%C0010&");
        delay_ms(100);

        botao_conectar.setEnabled(false);
        botao_desconectar.setEnabled(false);
        botao_iniciar.setEnabled(false);
        botao_parar.setEnabled(false);

        tituloLeitura.setText("Reading Stop");
        statusLeitura.setText("Cycle Ending ...");
        statusLeitura.setIcon(new javax.swing.ImageIcon(iconeLeitura + "pontoOrigem_32x32" + ".png"));

        statusLeitura.setVisible(false);
        statusStop.setVisible(true);
        statusStop.setIcon(new javax.swing.ImageIcon(iconeLeitura + "warning_32x32" + ".png"));

        idDosimetro.requestFocus();
    }//GEN-LAST:event_botao_pararActionPerformed

    private void opcaoTestarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_opcaoTestarActionPerformed
        if (telaTesteInicial == null) {
            telaTesteInicial = new TelaAutoteste();
        } else {
            telaTesteInicial.setVisible(true);
        }
        idDosimetro.requestFocus();
    }//GEN-LAST:event_opcaoTestarActionPerformed

    private void opcaoConfigurarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_opcaoConfigurarActionPerformed
        if (telaLogin == null) {
            telaLogin = new TelaLogin();
        } else {
            telaLogin.setVisible(true);
        }
    }//GEN-LAST:event_opcaoConfigurarActionPerformed

    private void opcaoSairActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_opcaoSairActionPerformed
        System.exit(0);
    }//GEN-LAST:event_opcaoSairActionPerformed

    private void loginAdminActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_loginAdminActionPerformed
        if (telaLogin == null) {
            telaLogin = new TelaLogin();
        } else {
            telaLogin.setVisible(true);
        }
    }//GEN-LAST:event_loginAdminActionPerformed

    private void pesquisarResultadosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_pesquisarResultadosActionPerformed
        if (telaResultados == null) {
            telaResultados = new TelaResultados();
        } else {
            telaResultados.setVisible(true);
        }
    }//GEN-LAST:event_pesquisarResultadosActionPerformed

    private void limparTabelaLeituraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_limparTabelaLeituraActionPerformed
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        idDosimetro.requestFocus();
        tabelaLeitura
                .setDefaultRenderer(String.class,
                        centerRenderer);
        // limpar Tabela
        int numLinhas = tabelaLeitura.getModel().getRowCount();
        for (int i = 0; i < numLinhas; i++) {
            tabelaLeitura.setValueAt("", i, 0);    // data
            tabelaLeitura.setValueAt("", i, 1);    // ID dosimetro
            tabelaLeitura.setValueAt("", i, 2);    // Hp007
            tabelaLeitura.setValueAt("", i, 3);    // Hp10
            tabelaLeitura.setValueAt("", i, 4);    // Status
        }
        JOptionPane.showMessageDialog(null, "Deleted all table row!",
                "System Warning", JOptionPane.INFORMATION_MESSAGE);
        idDosimetro.requestFocus();
        linhaTabela = 0;
        botao_relatorioDose.setEnabled(false);
    }//GEN-LAST:event_limparTabelaLeituraActionPerformed

    private void idDosimetroActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_idDosimetroActionPerformed
        try {
            String IDAtual = idDosimetro.getText().substring(0, 10);
            idDosimetro.setText(IDAtual);

            idDosimetro.requestFocus();
            idDosimetro.setCaretPosition(0);

            ultimoIDdosimetro = idDosimetro.getText();

            // modo de operação calibração: "2"
            if (parametrosLeitura[3].equals("2")) {
                //System.out.println("Modo de Operacao: " + parametrosLeitura[3]);
                idDosimetro.setCaretPosition(0);
                idDosimetro.requestFocus();

            } else {  // modo de leitura automática: "1"
                // faz consulta ID no BD para pegar ECC, RCF e BG dosimetro
                idDosimetro.setCaretPosition(0);
                idDosimetro.requestFocus();
            }
            get_dadosDosimetro();
        } catch (Exception er) {
            System.out.println("Falha na Leitura de código de barras: Corrompido - " + er);
        }
    }//GEN-LAST:event_idDosimetroActionPerformed

    private void sonsLeituraMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_sonsLeituraMouseClicked
        ImageIcon som_on = new ImageIcon("C:/OSLMeter3001A_V3.0/src/ImagensPNG/speakerON_24x24.png");
        ImageIcon som_off = new ImageIcon("C:/OSLMeter3001A_V3.0/src/ImagensPNG/speakerOFF_24x24.png");

        try {
            if (sonsLeitura.getText().equals("ON")) {
                sonsLeitura.setText("OFF");
                sonsLeitura.setIcon(som_off);
            } else {
                sonsLeitura.setText("ON");
                sonsLeitura.setIcon(som_on);
            }
        } catch (Exception e) {
            //System.out.println("Erro no som!");
            registrarErro("Alarm sound error");
        }
        idDosimetro.requestFocus();
    }//GEN-LAST:event_sonsLeituraMouseClicked

    private void tabelaLeituraMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tabelaLeituraMouseClicked
        idDosimetro.requestFocus();
    }//GEN-LAST:event_tabelaLeituraMouseClicked

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        identificarConexao();
        if (parametrosComunicacaoTXT[2].equals("conectado")) {
            escreverArquivoComunicacao(); // salvar porta de comunicacao COMX  
            flagConexao = false;
            habilitarEscrita();
            delay_ms(1500);
            enviarUmaString("#S1%C1010&"); // comando desabilitar botao start
            delay_ms(100);
            fecharCom();
            botao_conectar.setEnabled(true);
            botao_desconectar.setEnabled(false);
            botao_iniciar.setEnabled(false);
            botao_parar.setEnabled(false);
        }
    }//GEN-LAST:event_formWindowClosed

    public static void main(String args[]) {
        String tema1 = "com.jtattoo.plaf.texture.TextureLookAndFeel";     // textura 
        String tema2 = "com.jtattoo.plaf.smart.SmartLookAndFeel";         // azul claro
        String tema3 = "com.jtattoo.plaf.noire.NoireLookAndFeel";         // preto e dourado
        String tema4 = "com.jtattoo.plaf.acryl.AcrylLookAndFeel";         // preto e cinza
        String tema5 = "com.jtattoo.plaf.aero.AeroLookAndFeel";           // cinza e azul
        String tema6 = "com.jtattoo.plaf.aluminium.AluminiumLookAndFeel"; // cinza e amarelo
        String tema7 = "com.jtattoo.plaf.bernstein.BernsteinLookAndFeel"; // amarelo e textura
        String tema8 = "com.jtattoo.plaf.fast.FastLookAndFeel";           // cinza
        String tema9 = "com.jtattoo.plaf.graphite.GraphiteLookAndFeel";   // preto e amarelo
        String tema10 = "com.jtattoo.plaf.hifi.HiFiLookAndFeel";          // preto
        String tema11 = "com.jtattoo.plaf.luna.LunaLookAndFeel";          // azul XP
        String tema12 = "com.jtattoo.plaf.mcwin.McWinLookAndFeel";        // macOS
        String tema13 = "com.jtattoo.plaf.mint.MintLookAndFeel";          // cinza e azul

        // aparencia da janela - Look and Feel 
        try {
            Properties props = new Properties();
            props.put("logoString", "OSLMeter3001A V3.0"); // retirar titulo jTattoo

            // aplicar tema em todas as janelas
            GraphiteLookAndFeel.setCurrentTheme(props);  // tema9

            // ------------------------------- 
            // aplicar tema em todas as janelas
            UIManager.put("MenuItem.acceleratorDelimiter", "+");
            UIManager.put("ProgressBar.foreground", Color.darkGray);

            UIManager.setLookAndFeel(tema9); // // preto e amarelo

        } catch (ClassNotFoundException ex) {
            System.out.println(ex);
        } catch (InstantiationException ex) {
            System.out.println(ex);
        } catch (IllegalAccessException ex) {
            System.out.println(ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            System.out.println(ex);
        }
        // construir e exibir tela de leitura
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new TelaLeitura().setVisible(true);

            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton botao_conectar;
    private javax.swing.JButton botao_desconectar;
    private javax.swing.JButton botao_iniciar;
    private javax.swing.JButton botao_parar;
    private javax.swing.JButton botao_relatorioDose;
    private javax.swing.JLabel dadosLeitura;
    private javax.swing.JLabel iconeTorre;
    private javax.swing.JTextField idDosimetro;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JMenu jMenu1;
    private javax.swing.JMenu jMenu2;
    private javax.swing.JMenu jMenu3;
    private javax.swing.JMenu jMenu5;
    private javax.swing.JMenuBar jMenuBar1;
    private javax.swing.JMenuItem jMenuItem5;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JPopupMenu.Separator jSeparator1;
    private javax.swing.JLabel leitura_Hp;
    private javax.swing.JButton limparTabelaLeitura;
    private javax.swing.JMenuItem loginAdmin;
    private javax.swing.JCheckBox modoZerador;
    private javax.swing.JLabel numDosimetros;
    private javax.swing.JMenuItem opcaoConfigurar;
    private javax.swing.JMenuItem opcaoSair;
    private javax.swing.JMenuItem opcaoTestar;
    private javax.swing.JPanel painelDados;
    private javax.swing.JDesktopPane painelDesktop;
    private javax.swing.JPanel painelMensagens;
    private javax.swing.JMenuItem pesquisarResultados;
    private javax.swing.JLabel sonsLeitura;
    private javax.swing.JLabel statusLeitura;
    private javax.swing.JLabel statusStop;
    private javax.swing.JTable tabelaLeitura;
    private javax.swing.JLabel tituloDados;
    private javax.swing.JLabel tituloLeitura;
    // End of variables declaration//GEN-END:variables
}
