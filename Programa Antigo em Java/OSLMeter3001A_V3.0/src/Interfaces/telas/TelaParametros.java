// *****************************************
/*  
 *   RADinstruments LTDA - LMRI/DEN/UFPE
 *       Sistema OSL Automático V3.0
 *         (C)2025 Charles Nilton
 *      Data: 16/07/2025, hora: 11:43
 */
// *****************************************
package Interfaces.telas;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.UIManager;
import java.io.PrintWriter;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.ButtonGroup;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class TelaParametros extends javax.swing.JFrame {

    private String formato = "HH:mm:ss dd/MM/yyyy";
    private String horaDataSistema = "";
    private String hora = "";
    private String data = "";
    private String nomeArquivo = "";
    private String tipoOperacao = "";
    private String valorTempoLeitura = "";
    private String valorTempoZeramento = "";
    private String valorPotenciaLEDLeitura = "";
    private String valorPotenciaLEDZeramento = "";
    private String valorGanhoPMT = "";
    private String arquivoDeTexto = "";
    private String parametrosComunicao[] = new String[4];
    private JFileChooser fileChooser;
    private JRadioButton ultimoSelecionado = null;
    private String parametrosLeitura[] = new String[100];

    // caminho do arquivo de parametros
    private String caminhoAbsolutoArqParametros = "C:/OSLMeter3001A_V3.0/"
            + "perfil/parametros.txt";

    public TelaParametros() {
        try {
            String caminhoAbsolutoImagem = "C:/OSLMeter3001A_V3.0/"
                    + "src/ImagensPNG/OSLmeter_32x29.png";
            setIconImage(new ImageIcon(caminhoAbsolutoImagem).getImage());
            initComponents();
            this.getRootPane().setDefaultButton(abrirParametros);
            fileChooser = new JFileChooser();

            modoAutomatico.setSelected(true); // Modo padrão
            ultimoSelecionado = modoAutomatico;
            get_Parametros();
            
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel(" Falha na inicialização de Parâmetros!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    // salvar arquivo com parametros de leitura
    public void set_Arquivo(String caminhoDoArquivo) {
        try {
            //PrintWriter saida = new PrintWriter(new FileWriter(caminhoDoArquivo)); // ".txt ou .csv"
            // data
            arquivoDeTexto += data + "\r\n";
            // hora
            arquivoDeTexto += hora + "\r\n";
            // nome parametros
            arquivoDeTexto += nomeArquivo + "\r\n";
            // modo de operacao
            arquivoDeTexto += tipoOperacao + "\r\n";
            // ganho da PMT
            arquivoDeTexto += valorGanhoPMT + "\r\n";
            // tempo de leitura
            arquivoDeTexto += valorTempoLeitura + "\r\n";
            // potencia LED leitura
            arquivoDeTexto += valorPotenciaLEDLeitura + "\r\n";
            // tempo de zeramento
            arquivoDeTexto += valorTempoZeramento + "\r\n";
            // potencia LED zeramento
            arquivoDeTexto += valorPotenciaLEDZeramento + "\r\n";

            //System.out.println(arquivoDeTexto);
            //saida.print(arquivoDeTexto);
            //saida.close();
            File file = new File(caminhoAbsolutoArqParametros);
            //File file = new File("perfil/parametros.txt");
            if (!file.exists()) {
                file.createNewFile();
            }

            FileWriter writer = new FileWriter(file);
            writer.write(arquivoDeTexto);
            writer.flush();
            writer.close();

            arquivoDeTexto = "";

        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao criar arquivo Parâmetros!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
    }

    // verificar conexao do sistema OSLMeter3001A 
    public int identificarConexao() {
        int flagConexao = 0;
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
                    parametrosComunicao[i] = linha;
                    //System.out.printf("%s\n", parametrosComunicao[i]);
                    i++;
                }
            } while (linha != null);
            arq.close();

            // verificar conexao na tela de Leitura
            if (parametrosComunicao[2].equals("desconectado")) {
                flagConexao = 1;
            } else if (parametrosComunicao[2].equals("conectado")) {
                flagConexao = 2;
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha ao identificar porta!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
        }
        return flagConexao;
    }

    public void get_Parametros() {
        // "#S1%M1G3L03000P4Z06000Q3&"  novo formato- 16/07/25
        String caminhoRelativoArqParametros = "C:/OSLMeter3001A_V3.0/"
                + "perfil/parametros.txt";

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

        // atualizar tela de parametros
        // ------------------------------------------
        // nome do arquivo 
        nomeParametros.setText(parametrosLeitura[2]);

        // modo de operacao automatico
        if (parametrosLeitura[3].equals("1")) {
            modoAutomatico.setSelected(true);
            modoCalibracao.setSelected(false);
        }
        // modo de operacao calibracao
        if (parametrosLeitura[3].equals("2")) {
            modoAutomatico.setSelected(false);
            modoCalibracao.setSelected(true);
        }

        // valor ganho PMT
        ganhoPMT.setValue(Integer.parseInt(parametrosLeitura[4]));

        // valor tempo de leitura
        tempoLeitura.setSelectedItem(parametrosLeitura[5]);

        // valor potencia LED leitura
        potenciaLEDLeitura.setValue(Integer.parseInt(parametrosLeitura[6]));

        // tempo de zeramento
        tempoZeramento.setSelectedItem(parametrosLeitura[7]);

        // valor potencia LED zeramento
        potenciaLEDZeramento.setValue(Integer.parseInt(parametrosLeitura[8]));

    }

    void delay_ms(int tempo) {
        try {
            Thread.sleep(tempo);
        } catch (InterruptedException ex) {
            System.out.println("Falha thread delay");
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel4 = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        nomeParametros = new javax.swing.JTextField();
        abrirParametros = new javax.swing.JButton();
        salvarParametros = new javax.swing.JButton();
        jPanel3 = new javax.swing.JPanel();
        jLabel9 = new javax.swing.JLabel();
        ganhoPMT = new javax.swing.JSlider();
        jPanel1 = new javax.swing.JPanel();
        jLabel11 = new javax.swing.JLabel();
        tempoLeitura = new javax.swing.JComboBox<>();
        jLabel8 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        tempoZeramento = new javax.swing.JComboBox<>();
        potenciaLEDZeramento = new javax.swing.JSlider();
        jLabel7 = new javax.swing.JLabel();
        potenciaLEDLeitura = new javax.swing.JSlider();
        jLabel10 = new javax.swing.JLabel();
        modoAutomatico = new javax.swing.JRadioButton();
        modoCalibracao = new javax.swing.JRadioButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Settings");
        setResizable(false);

        jPanel4.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        jLabel2.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel2.setText("File Name:");

        nomeParametros.setText("Setconfig");
        nomeParametros.setToolTipText("File Name");

        abrirParametros.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        abrirParametros.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/abrir_30x30.png"))); // NOI18N
        abrirParametros.setText("Open");
        abrirParametros.setToolTipText("Open File");
        abrirParametros.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        abrirParametros.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                abrirParametrosActionPerformed(evt);
            }
        });

        salvarParametros.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        salvarParametros.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/salvar_28x28.png"))); // NOI18N
        salvarParametros.setText("Save");
        salvarParametros.setToolTipText("Save File");
        salvarParametros.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        salvarParametros.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                salvarParametrosActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addGap(17, 17, 17)
                .addComponent(jLabel2)
                .addGap(18, 18, 18)
                .addComponent(nomeParametros, javax.swing.GroupLayout.PREFERRED_SIZE, 223, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(43, 43, 43)
                .addComponent(abrirParametros)
                .addGap(18, 18, 18)
                .addComponent(salvarParametros, javax.swing.GroupLayout.PREFERRED_SIZE, 95, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(18, Short.MAX_VALUE))
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel4Layout.createSequentialGroup()
                .addContainerGap(19, Short.MAX_VALUE)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(nomeParametros, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel2)
                    .addComponent(abrirParametros, javax.swing.GroupLayout.PREFERRED_SIZE, 41, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(salvarParametros, javax.swing.GroupLayout.PREFERRED_SIZE, 41, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15))
        );

        jPanel3.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        jLabel9.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel9.setText(" Photomultiplier Gain (PMT):");

        ganhoPMT.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        ganhoPMT.setMajorTickSpacing(1);
        ganhoPMT.setMaximum(4);
        ganhoPMT.setMinimum(1);
        ganhoPMT.setMinorTickSpacing(1);
        ganhoPMT.setPaintLabels(true);
        ganhoPMT.setPaintTicks(true);
        ganhoPMT.setSnapToTicks(true);
        ganhoPMT.setToolTipText("PMT Gain");
        ganhoPMT.setValue(3);
        ganhoPMT.setAutoscrolls(true);
        ganhoPMT.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addComponent(jLabel9)
                .addGap(33, 33, 33)
                .addComponent(ganhoPMT, javax.swing.GroupLayout.PREFERRED_SIZE, 352, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(9, 9, 9)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(ganhoPMT, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel9, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(23, Short.MAX_VALUE))
        );

        jPanel1.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        jLabel11.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel11.setText("Reader Time (ms):");

        tempoLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tempoLeitura.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "1000", "2000", "3000", "4000", "5000", "6000", "7000", "8000", "9000", "10000" }));
        tempoLeitura.setSelectedIndex(2);
        tempoLeitura.setToolTipText("Reading Time");

        jLabel8.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel8.setText("Automatic Mode:");

        jLabel5.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel5.setText("Eraser Time (ms):");

        jLabel6.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel6.setText("LED Power (mW/cm²):");

        tempoZeramento.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tempoZeramento.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "5000", "10000", "15000", "20000", "25000", "30000", "35000", "40000", "50000", "60000" }));
        tempoZeramento.setToolTipText("Erasing Time");

        potenciaLEDZeramento.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        potenciaLEDZeramento.setMajorTickSpacing(1);
        potenciaLEDZeramento.setMaximum(4);
        potenciaLEDZeramento.setMinimum(1);
        potenciaLEDZeramento.setMinorTickSpacing(1);
        potenciaLEDZeramento.setPaintLabels(true);
        potenciaLEDZeramento.setPaintTicks(true);
        potenciaLEDZeramento.setSnapToTicks(true);
        potenciaLEDZeramento.setToolTipText("Light Intensity");
        potenciaLEDZeramento.setValue(3);
        potenciaLEDZeramento.setAutoscrolls(true);
        potenciaLEDZeramento.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));

        jLabel7.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel7.setText("LED Power (mW/cm²):");

        potenciaLEDLeitura.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        potenciaLEDLeitura.setMajorTickSpacing(1);
        potenciaLEDLeitura.setMaximum(4);
        potenciaLEDLeitura.setMinimum(1);
        potenciaLEDLeitura.setMinorTickSpacing(1);
        potenciaLEDLeitura.setPaintLabels(true);
        potenciaLEDLeitura.setPaintTicks(true);
        potenciaLEDLeitura.setSnapToTicks(true);
        potenciaLEDLeitura.setToolTipText("Light Intensity");
        potenciaLEDLeitura.setAutoscrolls(true);
        potenciaLEDLeitura.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));

        jLabel10.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        jLabel10.setText("Calibration Mode:");

        modoAutomatico.setSelected(true);
        modoAutomatico.setToolTipText("Enable Automatic");
        modoAutomatico.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                modoAutomaticoActionPerformed(evt);
            }
        });

        modoCalibracao.setToolTipText("Enable Calibration");
        modoCalibracao.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                modoCalibracaoActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel11, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel8, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(tempoLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(potenciaLEDLeitura, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modoAutomatico, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(56, 56, 56)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER, false)
                    .addComponent(jLabel5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel10, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(tempoZeramento, 0, 100, Short.MAX_VALUE)
                    .addComponent(potenciaLEDZeramento, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addComponent(modoCalibracao, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel8)
                    .addComponent(jLabel10)
                    .addComponent(modoAutomatico)
                    .addComponent(modoCalibracao))
                .addGap(12, 12, 14)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tempoLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tempoZeramento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel7)
                    .addComponent(potenciaLEDLeitura, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel6)
                    .addComponent(potenciaLEDZeramento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(9, 9, 9))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel4, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );

        setSize(new java.awt.Dimension(616, 348));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void salvarParametrosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_salvarParametrosActionPerformed
        // "#S1%M1G3L03000P4Z06000Q3&"  novo formato- 16/07/25

        arquivoDeTexto = "";
        int retornoConexao = 0;
        retornoConexao = identificarConexao();

        if (retornoConexao == 1) { // desconectado
            if (nomeParametros.getText().equals("")) {
                JOptionPane.showMessageDialog(null, new JLabel("Digite nome do arquivo!", JLabel.CENTER),
                        "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            } else {
                horaDataSistema = new SimpleDateFormat(formato).format(new Date());
                // hora
                hora = horaDataSistema.substring(0, 8);
                // data
                data = horaDataSistema.substring(9, 19);
                // nome do arquivo
                nomeArquivo = nomeParametros.getText();

                // modo de operacao automatico
                if (modoAutomatico.isSelected()) {
                    tipoOperacao = "1";
                }
                // modo de operacao calibracao
                if (modoCalibracao.isSelected()) {
                    tipoOperacao = "2";
                }

                // valor de ganho PMT
                switch (ganhoPMT.getValue()) {
                    case 1:
                        valorGanhoPMT = "1"; // 30 PotDig
                        break;
                    case 2:
                        valorGanhoPMT = "2"; // 25 PotDig
                        break;
                    case 3:
                        valorGanhoPMT = "3"; // 15 PotDig
                        break;
                    case 4:
                        valorGanhoPMT = "4"; // 10 PotDig
                        break;
                    default:
                        break;
                }

                // tempo de leitura
                valorTempoLeitura = tempoLeitura.getSelectedItem().toString();

                // valor potencia LED Leitura
                switch (potenciaLEDLeitura.getValue()) {
                    case 1:
                        valorPotenciaLEDLeitura = "1"; // 10% potLED
                        break;
                    case 2:
                        valorPotenciaLEDLeitura = "2"; // 25% potLED
                        break;
                    case 3:
                        valorPotenciaLEDLeitura = "3";  // 50% potLED
                        break;
                    case 4:
                        valorPotenciaLEDLeitura = "4"; // 100% potLED
                        break;
                    default:
                        break;
                }

                // tempo de zeramento
                valorTempoZeramento = tempoZeramento.getSelectedItem().toString();

                // valor potencia LED Zeramento
                switch (potenciaLEDZeramento.getValue()) {
                    case 1:
                        valorPotenciaLEDZeramento = "1"; // 10% potLED
                        break;
                    case 2:
                        valorPotenciaLEDZeramento = "2"; // 25% potLED
                        break;
                    case 3:
                        valorPotenciaLEDZeramento = "3";  // 50% potLED
                        break;
                    case 4:
                        valorPotenciaLEDZeramento = "4"; // 100% potLED
                        break;
                    default:
                        break;
                }

                // titulo da janela salvar parametros
                fileChooser.setDialogTitle("Salvar");
                //------------------
                //fileChooser.setSelectedFile(new File(nomeParametros.getText())); // colocar nome do arquivo
                fileChooser.setSelectedFile(new File(caminhoAbsolutoArqParametros)); // colocar caminho completo arquivo

                //------------------
                int res = fileChooser.showSaveDialog(this);
                File arq = fileChooser.getSelectedFile();

                if (res == JFileChooser.APPROVE_OPTION) {
                    try {
                        // metodo salvar arquivo
                        set_Arquivo(arq.getPath());
                        JOptionPane.showMessageDialog(null, new JLabel("Parâmetros salvos com sucesso!", JLabel.CENTER),
                                "Mensagem do sistema", JOptionPane.CLOSED_OPTION);
                    } catch (Exception ioe) {
                        JOptionPane.showMessageDialog(null, new JLabel("Falha ao salvar arquivo Parâmetros!", JLabel.CENTER),
                                "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
                    }
                }
            }
        } else if (retornoConexao == 2) { // conectado
            JOptionPane.showMessageDialog(null, new JLabel("Desconectar na tela de Leitura para carregar novo parâmetro!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            this.dispose();
        }
    }//GEN-LAST:event_salvarParametrosActionPerformed

    private void abrirParametrosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_abrirParametrosActionPerformed
        // "#S1%M3G3L03000P4Z06000Q3&"  novo formato- 26/06/25

        arquivoDeTexto = "";
        int retornoConexao = 0;
        retornoConexao = identificarConexao();

        if (retornoConexao == 1) { // desconectado
            try {
                String parametros[] = new String[1000];
                JFileChooser abrir = new JFileChooser(caminhoAbsolutoArqParametros); // colocar caminho completo arquivo

                // titulo da janela abrir parametros
                abrir.setDialogTitle("Abrir");
                int retorno = abrir.showOpenDialog(this);

                if (retorno == JFileChooser.APPROVE_OPTION) {
                    FileReader arq;
                    String caminhoRelativo = abrir.getSelectedFile().getAbsolutePath();
                    arq = new FileReader(caminhoRelativo);
                    BufferedReader lerArq = new BufferedReader(arq);
                    String linha = "";
                    int i = 0;
                    do {
                        linha = lerArq.readLine();
                        if (linha != null) {
                            parametros[i] = linha;
                            arquivoDeTexto += linha + "\r\n";
                            //System.out.printf("%s\n", linha);
                            //System.out.println(parametros[i]);
                            i++;
                        }
                    } while (linha != null);
                    arq.close();

                    // atualizar tela de parametros
                    // ------------------------------------------
                    // nome do arquivo 
                    nomeParametros.setText(parametros[2]);

                    // modo de operacao automatico
                    if (parametros[3].equals("1")) {
                        modoAutomatico.setSelected(true);
                        modoCalibracao.setSelected(false);
                    }
                    // modo de operacao calibracao
                    if (parametros[3].equals("2")) {
                        modoAutomatico.setSelected(false);
                        modoCalibracao.setSelected(true);
                    }

                    // valor ganho PMT
                    ganhoPMT.setValue(Integer.parseInt(parametros[4]));

                    // valor tempo de leitura
                    tempoLeitura.setSelectedItem(parametros[5]);

                    // valor potencia LED leitura
                    potenciaLEDLeitura.setValue(Integer.parseInt(parametros[6]));

                    // tempo de zeramento
                    tempoZeramento.setSelectedItem(parametros[7]);

                    // valor potencia LED zeramento
                    potenciaLEDZeramento.setValue(Integer.parseInt(parametros[8]));
                    //------------------------------------------

                    JOptionPane.showMessageDialog(null, new JLabel("Parâmetros carregados com sucesso!", JLabel.CENTER),
                            "Mensagem do sistema", JOptionPane.CLOSED_OPTION);
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(null, new JLabel("Falha ao abrir arquivo Parâmetros!", JLabel.CENTER),
                        "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            }
        } else if (retornoConexao == 2) { // conectado
            JOptionPane.showMessageDialog(null, new JLabel("Desconectar na tela de Leitura para carregar novo parâmetro!", JLabel.CENTER),
                    "Mensagem do sistema", JOptionPane.PLAIN_MESSAGE);
            this.dispose();
        }
    }//GEN-LAST:event_abrirParametrosActionPerformed

    private void modoAutomaticoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modoAutomaticoActionPerformed
        if (modoAutomatico.isSelected()) {
            modoCalibracao.setSelected(false);
            ultimoSelecionado = modoAutomatico;
        } else {
            // Impede desmarcar
            ultimoSelecionado.setSelected(true);
        }
    }//GEN-LAST:event_modoAutomaticoActionPerformed

    private void modoCalibracaoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modoCalibracaoActionPerformed
        if (modoCalibracao.isSelected()) {
            modoAutomatico.setSelected(false);
            ultimoSelecionado = modoCalibracao;
        } else {
            // Impede desmarcar
            ultimoSelecionado.setSelected(true);
        }
    }//GEN-LAST:event_modoCalibracaoActionPerformed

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
            java.util.logging.Logger.getLogger(TelaLogin.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(TelaLogin.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(TelaLogin.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(TelaLogin.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException ex) {
            java.util.logging.Logger.getLogger(TelaParametros.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(TelaParametros.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(TelaParametros.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(TelaParametros.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new TelaParametros().setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton abrirParametros;
    private javax.swing.JSlider ganhoPMT;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JRadioButton modoAutomatico;
    private javax.swing.JRadioButton modoCalibracao;
    private javax.swing.JTextField nomeParametros;
    private javax.swing.JSlider potenciaLEDLeitura;
    private javax.swing.JSlider potenciaLEDZeramento;
    private javax.swing.JButton salvarParametros;
    private javax.swing.JComboBox<String> tempoLeitura;
    private javax.swing.JComboBox<String> tempoZeramento;
    // End of variables declaration//GEN-END:variables
}
