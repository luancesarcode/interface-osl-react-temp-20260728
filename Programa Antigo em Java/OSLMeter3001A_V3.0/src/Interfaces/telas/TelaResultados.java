// *****************************************
/*  
 *   RADinstruments LTDA - LMRI/DEN/UFPE
 *       Sistema OSL Automático V3.0
 *         (C)2025 Charles Nilton
 *      Data: 28/08/2025, hora: 13:11
 */
// *****************************************
package Interfaces.telas;

import java.sql.*;
import net.proteanit.sql.DbUtils;
import javax.swing.ImageIcon;
import java.awt.HeadlessException;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.text.ParseException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.awt.Desktop;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import javax.swing.JFileChooser;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import javax.swing.JPopupMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import javax.swing.*;
import java.awt.datatransfer.*;
import javax.swing.JTable;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.JLabel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

public final class TelaResultados extends javax.swing.JFrame {

    private String parametrosLeitura[] = new String[100000];
    private String dadosExcel[] = new String[100000];
    private int flagPesquisar = 0;
    private JFileChooser abrir = new JFileChooser();
    private JFileChooser exportar = new JFileChooser();
    private int valorMinimo = 9999999;
    private int valorMaximo = 0;
    private int valorAcumulado = 0;
    private String enderecoArquivos[] = new String[50];
    private String dadosLeitura[] = new String[100000];
    private String dadosAux[] = new String[100000];
    private int linhaTabela = 0;
    private int flagTabelas = 0;
    private String arquivoDeTexto = "";
    private JFileChooser fileChooser = new JFileChooser();

    private static final String URL = "jdbc:mysql://127.0.0.1:3306/bd_osl_reader_auto"; // Endereco e nome banco de dados
    private static final String USER = "root";  // nome usuario
    private static final String PASS = "admin"; // senha 
    private static final String DRIVER = "com.mysql.cj.jdbc.Driver"; // nome driver

    Connection con = null;
    PreparedStatement pst = null;
    ResultSet rs = null;

    public TelaResultados() {
        try {
            String caminhoAbsolutoImagem = "C:/OSLMeter3001A_V3.0/"
                    + "src/ImagensPNG/OSLmeter_32x29.png";
            setIconImage(new ImageIcon(caminhoAbsolutoImagem).getImage());
            initComponents();
            iniciarTelaResultados();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, new JLabel("Falha na inicialização de Resultados!", JLabel.CENTER),
                    "System message", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public void iniciarTelaResultados() {
        //------------------
        Calendar calendar = Calendar.getInstance();  // cria o obj calendar e atribui a hora e data do sistema
        Date date = calendar.getTime();              // transforma o obj calendar em obj Date
        String data = new SimpleDateFormat("dd-MM-yyyy").format(date);
        String hora = new SimpleDateFormat("HH:mm:ss").format(date);

        //filtroData_buscar.setDate(date);
        //filtroData_deletar.setDate(date);
        filtroData_buscar.setDate(null);
        filtroData_deletar.setDate(null);
        //System.out.println(data + " " + hora);

        // habilita copiar com botao direito do mouse
        habilitarCopiaMouse(tabela_EccDosimetros_resultados);
        habilitarCopiaMouse(tabela_RcfReader_resultados);
        habilitarCopiaMouse(tabela_HistoricoDose_resultados);
        habilitarCopiaMouse(tabela_HistoricoBranco_resultados);
        //------------------
        // habilita colar com botao direito do mouse
        habilitarColarMouse(idDosimetro_cadastrar);
        habilitarColarMouse(eccHp10_cadastrar);
        habilitarColarMouse(eccHp007_cadastrar);
        habilitarColarMouse(idLeitora_cadastrar);
        habilitarColarMouse(rcfLeitora_cadastrar);

        habilitarColarMouse(idDosimetro_atualizar);
        habilitarColarMouse(eccHp10_atualizar);
        habilitarColarMouse(eccHp007_atualizar);
        habilitarColarMouse(idLeitora_atualizar);
        habilitarColarMouse(rcfLeitora_atualizar);

        habilitarColarMouse(id_pesquisar_deletar);
        habilitarColarMouse(id_pesquisar_buscar);

        // -----------------
        DefaultTableModel tm = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
        TableRowSorter<TableModel> sorter = new TableRowSorter<>(tm);
        tabela_EccDosimetros_resultados.setRowSorter(sorter);
    }

    public void habilitarCopiaMouse(JTable tabela) {
        // Permitir seleção de células
        tabela.setCellSelectionEnabled(true);
        tabela.setRowSelectionAllowed(true);
        tabela.setColumnSelectionAllowed(true);

        // Criar menu popup
        JPopupMenu popupMenu = new JPopupMenu();
        JMenuItem copyItem = new JMenuItem("Copiar");

        // Ação do botão "Copiar"
        copyItem.addActionListener(e -> {
            int[] rows = tabela.getSelectedRows();
            int[] cols = tabela.getSelectedColumns();

            // Verificação robusta: se nenhuma célula estiver selecionada
            if (rows.length == 0 || cols.length == 0 || tabela.getSelectedRowCount() == 0 || tabela.getSelectedColumnCount() == 0) {
                JOptionPane.showMessageDialog(null, "Selecione os dados que deseja copiar.",
                        "Aviso", JOptionPane.INFORMATION_MESSAGE);
                return;
            }

            StringBuilder sb = new StringBuilder();
            for (int row : rows) {
                for (int col : cols) {
                    if (tabela.isCellSelected(row, col)) {
                        Object value = tabela.getValueAt(row, col);
                        sb.append(value != null ? value.toString() : "").append("\t");
                    }
                }
                sb.append("\n");
            }

            String textoCopiado = sb.toString().trim();
            if (textoCopiado.isEmpty()) {
                JOptionPane.showMessageDialog(null, "Selecione os dados que deseja copiar.",
                        "Aviso", JOptionPane.INFORMATION_MESSAGE);
                return;
            }

            StringSelection selection = new StringSelection(textoCopiado);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
        });

        popupMenu.add(copyItem);
        tabela.setComponentPopupMenu(popupMenu);
    }

    public void habilitarColarMouse(JTextField campo) {
        // Criar menu popup
        JPopupMenu popupMenu = new JPopupMenu();
        JMenuItem colarItem = new JMenuItem("Colar");

        // Ação de colar
        colarItem.addActionListener(e -> {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            try {
                String texto = (String) clipboard.getData(DataFlavor.stringFlavor);
                if (texto != null && !texto.isEmpty()) {
                    campo.setText(texto);
                } else {
                    JOptionPane.showMessageDialog(null, "A área de transferência está vazia.",
                            "Aviso", JOptionPane.INFORMATION_MESSAGE);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(null, "Erro ao colar dados.",
                        "Erro", JOptionPane.ERROR_MESSAGE);
            }
        });

        popupMenu.add(colarItem);
        campo.setComponentPopupMenu(popupMenu);
    }
//
//    public void exibirTabelas() {
//
//        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
//        symbols.setDecimalSeparator('.');
//        symbols.setGroupingSeparator(',');
//        DecimalFormat df = new DecimalFormat("#,##0.000", symbols);
//
//        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
//        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
//
//        Connection con = null;
//        PreparedStatement pst = null;
//        ResultSet rs = null;
//
//        try {
//            Class.forName(DRIVER);
//            con = DriverManager.getConnection(URL, USER, PASS);
//
//            DecimalFormat dfZeros = new DecimalFormat("0000000000"); // 10 dígitos com zeros à esquerda
//
//            // -----------------------------------------------------------
//            // ECC_DOSIMETROS
//            // -----------------------------------------------------------
//            String query1 = "SELECT * FROM ecc_dosimetros";
//            pst = con.prepareStatement(query1);
//            rs = pst.executeQuery();
//
//            tabela_EccDosimetros_resultados.setDefaultRenderer(Object.class, centerRenderer);
//            DefaultTableModel tm1 = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
//            tm1.setRowCount(0);
//
//            while (rs.next()) {
//                int dosimeterId = rs.getInt("dosimeter_id");
//                double dosimeterEccHp10 = rs.getDouble("ecc_hp10");
//                double dosimeterEccHp007 = rs.getDouble("ecc_hp007");
//                String dosimeterIdFormatado = dfZeros.format(dosimeterId);
//                String eccFormatadoHp10 = df.format(dosimeterEccHp10);
//                String eccFormatadoHp007 = df.format(dosimeterEccHp007);
//                tm1.addRow(new Object[]{
//                    dosimeterIdFormatado,
//                    eccFormatadoHp10,
//                    eccFormatadoHp007,
//                    rs.getString("begin_date"),
//                    rs.getString("end_date")
//                });
//            }
//            rs.close();
//            pst.close();
//
//            // -----------------------------------------------------------
//            // LEITORAS_OSL
//            // -----------------------------------------------------------
//            String query2 = "SELECT * FROM leitoras_osl";
//            pst = con.prepareStatement(query2);
//            rs = pst.executeQuery();
//
//            tabela_RcfReader_resultados.setDefaultRenderer(Object.class, centerRenderer);
//            DefaultTableModel tm2 = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
//            tm2.setRowCount(0);
//            df = new DecimalFormat("#,##0.0000000", symbols);
//
//            while (rs.next()) {
//                double rcf = rs.getDouble("reader_rcf");
//                String rcfFormatado = df.format(rcf);
//                tm2.addRow(new Object[]{
//                    rs.getString("reader_id"),
//                    rcfFormatado,
//                    rs.getString("reader_active"),
//                    rs.getString("begin_date"),
//                    rs.getString("end_date")
//                });
//            }
//            rs.close();
//            pst.close();
//
//            // -----------------------------------------------------------
//            // HISTORICO_DOSE
//            // -----------------------------------------------------------
//            String query3 = "SELECT * FROM historico_dose";
//            pst = con.prepareStatement(query3);
//            rs = pst.executeQuery();
//
//            tabela_HistoricoDose_resultados.setDefaultRenderer(Object.class, centerRenderer);
//            DefaultTableModel tm3 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
//            tm3.setRowCount(0);
//
//            // -------------------------------------
//            // 1. Buscar o RCF da primeira leitora
//            // -------------------------------------
//            double rcf = 1.0; // valor padrão
//            String queryRCF = "SELECT reader_rcf FROM leitoras_osl ORDER BY reader_id LIMIT 1";
//            try (PreparedStatement pstRCF = con.prepareStatement(queryRCF);
//                    ResultSet rsRCF = pstRCF.executeQuery()) {
//                if (rsRCF.next()) {
//                    rcf = rsRCF.getDouble("reader_rcf");
//                }
//            }
//
//            // -------------------------------------
//            // 2. Mapear ECCs por dosimeter_id
//            // -------------------------------------
//            Map<String, Double> mapaEccHp10 = new HashMap<>();
//            Map<String, Double> mapaEccHp007 = new HashMap<>();
//
//            String queryECC = "SELECT dosimeter_id, ecc_hp10, ecc_hp007 FROM ecc_dosimetros";
//            try (PreparedStatement pstECC = con.prepareStatement(queryECC);
//                    ResultSet rsECC = pstECC.executeQuery()) {
//                while (rsECC.next()) {
//                    String id = String.format("%010d", rsECC.getInt("dosimeter_id"));
//                    mapaEccHp10.put(id, rsECC.getDouble("ecc_hp10"));
//                    mapaEccHp007.put(id, rsECC.getDouble("ecc_hp007"));
//                }
//            }
//
//            // -------------------------------------
//            // 3. Preencher tabela com dose em mSv
//            // -------------------------------------
//            df = new DecimalFormat("#,##0.000", symbols); // Formato para mSv
//
//            while (rs.next()) {
//                String dosimeterId = rs.getString("dosimeter_id");
//                double hp10_dos = Double.parseDouble(rs.getString("hp10_dos"));
//                double hp007_dos = Double.parseDouble(rs.getString("hp007_dos"));
//
//                double eccHp10 = mapaEccHp10.getOrDefault(dosimeterId, 1.0);
//                double eccHp007 = mapaEccHp007.getOrDefault(dosimeterId, 1.0);
//
//                double hp10_mSv = hp10_dos * eccHp10 * rcf;
//                double hp007_mSv = hp007_dos * eccHp007 * rcf;
//
//                tm3.addRow(new Object[]{
//                    rs.getString("time_dos"),
//                    dosimeterId,
//                    df.format(hp10_mSv),
//                    df.format(hp007_mSv),
//                    rs.getString("status_dos")
//                });
//            }
//
//            rs.close();
//            pst.close();
//
//            // -----------------------------------------------------------
//            // HISTORICO_BRANCO
//            // -----------------------------------------------------------
//            String query4 = "SELECT * FROM historico_branco";
//            pst = con.prepareStatement(query4);
//            rs = pst.executeQuery();
//
//            tabela_HistoricoBranco_resultados.setDefaultRenderer(Object.class, centerRenderer);
//            DefaultTableModel tm4 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
//            tm4.setRowCount(0);
//
//            // -------------------------------------
//            // 1. Buscar o RCF da primeira leitora (já foi obtido antes, reusar valor "rcf")
//            // -------------------------------------
//            // -------------------------------------
//            // 2. Mapear ECCs por dosimeter_id (já foi feito, reusar mapas)
//            // -------------------------------------
//            // -------------------------------------
//            // 3. Preencher tabela com valores em mSv
//            // -------------------------------------
//            df = new DecimalFormat("#,##0.000", symbols); // Formato para mSv
//
//            while (rs.next()) {
//                String dosimeterId = rs.getString("dosimeter_id");
//                double hp10_bg = Double.parseDouble(rs.getString("hp10_bg"));
//                double hp007_bg = Double.parseDouble(rs.getString("hp007_bg"));
//
//                double eccHp10 = mapaEccHp10.getOrDefault(dosimeterId, 1.0);
//                double eccHp007 = mapaEccHp007.getOrDefault(dosimeterId, 1.0);
//
//                double hp10_bg_mSv = hp10_bg * eccHp10 * rcf;
//                double hp007_bg_mSv = hp007_bg * eccHp007 * rcf;
//
//                tm4.addRow(new Object[]{
//                    rs.getString("time_bg"),
//                    dosimeterId,
//                    df.format(hp10_bg_mSv),
//                    df.format(hp007_bg_mSv),
//                    rs.getString("status_bg")
//                });
//            }
//
//            rs.close();
//            pst.close();
//
//        } catch (SQLException se) {
//            System.out.println("Erro de conexão com o banco: " + se.getMessage());
//        } catch (ClassNotFoundException ce) {
//            System.out.println("Driver JDBC não encontrado: " + ce.getMessage());
//        } finally {
//            try {
//                if (rs != null) {
//                    rs.close();
//                }
//                if (pst != null) {
//                    pst.close();
//                }
//                if (con != null) {
//                    con.close();
//                }
//            } catch (SQLException e) {
//                System.out.println("Erro ao fechar conexão: " + e.getMessage());
//            }
//        }
//    }

    public void exibirTabelas() {
        String idFiltroDosimetro = id_pesquisar_buscar.getText();
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setDecimalSeparator('.');
        symbols.setGroupingSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0.000", symbols);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);

        Connection con = null;
        PreparedStatement pst = null;
        ResultSet rs = null;

        try {
            Class.forName(DRIVER);
            con = DriverManager.getConnection(URL, USER, PASS);

            DecimalFormat dfZeros = new DecimalFormat("0000000000");

            // -----------------------------------------------------------
            // ECC_DOSIMETROS (Filtrado pelo ID se informado)
            // -----------------------------------------------------------
            String query1 = "SELECT * FROM ecc_dosimetros";
            if (!idFiltroDosimetro.isEmpty()) {
                query1 += " WHERE dosimeter_id = ?";
            }
            pst = con.prepareStatement(query1);
            if (!idFiltroDosimetro.isEmpty()) {
                pst.setString(1, idFiltroDosimetro);
            }

            rs = pst.executeQuery();

            tabela_EccDosimetros_resultados.setDefaultRenderer(Object.class, centerRenderer);
            DefaultTableModel tm1 = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
            tm1.setRowCount(0);

            while (rs.next()) {
                int dosimeterId = rs.getInt("dosimeter_id");
                double dosimeterEccHp10 = rs.getDouble("ecc_hp10");
                double dosimeterEccHp007 = rs.getDouble("ecc_hp007");
                String dosimeterIdFormatado = dfZeros.format(dosimeterId);
                String eccFormatadoHp10 = df.format(dosimeterEccHp10);
                String eccFormatadoHp007 = df.format(dosimeterEccHp007);
                tm1.addRow(new Object[]{
                    dosimeterIdFormatado,
                    eccFormatadoHp10,
                    eccFormatadoHp007,
                    rs.getString("begin_date"),
                    rs.getString("end_date")
                });
            }
            rs.close();
            pst.close();

            // -----------------------------------------------------------
            // LEITORAS_OSL
            // -----------------------------------------------------------
            String query2 = "SELECT * FROM leitoras_osl";
            pst = con.prepareStatement(query2);
            rs = pst.executeQuery();

            tabela_RcfReader_resultados.setDefaultRenderer(Object.class, centerRenderer);
            DefaultTableModel tm2 = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
            tm2.setRowCount(0);
            df = new DecimalFormat("#,##0.0000000", symbols);

            while (rs.next()) {
                double rcfTemp = rs.getDouble("reader_rcf");
                String rcfFormatado = df.format(rcfTemp);
                tm2.addRow(new Object[]{
                    rs.getString("reader_id"),
                    rcfFormatado,
                    rs.getString("reader_active"),
                    rs.getString("begin_date"),
                    rs.getString("end_date")
                });
            }
            rs.close();
            pst.close();

            // -----------------------------------------------------------
            // Buscar RCF da primeira leitora
            // -----------------------------------------------------------
            double rcf = 1.0;
            String queryRCF = "SELECT reader_rcf FROM leitoras_osl ORDER BY reader_id LIMIT 1";
            try (PreparedStatement pstRCF = con.prepareStatement(queryRCF);
                    ResultSet rsRCF = pstRCF.executeQuery()) {
                if (rsRCF.next()) {
                    rcf = rsRCF.getDouble("reader_rcf");
                }
            }

            // -----------------------------------------------------------
            // Mapear ECCs por dosimeter_id
            // -----------------------------------------------------------
            Map<String, Double> mapaEccHp10 = new HashMap<>();
            Map<String, Double> mapaEccHp007 = new HashMap<>();

            String queryECC = "SELECT dosimeter_id, ecc_hp10, ecc_hp007 FROM ecc_dosimetros";
            try (PreparedStatement pstECC = con.prepareStatement(queryECC);
                    ResultSet rsECC = pstECC.executeQuery()) {
                while (rsECC.next()) {
                    String id = String.format("%010d", rsECC.getInt("dosimeter_id"));
                    mapaEccHp10.put(id, rsECC.getDouble("ecc_hp10"));
                    mapaEccHp007.put(id, rsECC.getDouble("ecc_hp007"));
                }
            }

            // -----------------------------------------------------------
            // HISTORICO_DOSE
            // -----------------------------------------------------------
            String query3 = "SELECT * FROM historico_dose";

            SimpleDateFormat dfData = new SimpleDateFormat("yyyy-MM-dd");
            java.util.Date data;
            java.sql.Date sqldata;
            String dataAUX = "";
            data = filtroData_buscar.getDate();
            try {
                sqldata = new java.sql.Date(data.getTime());
                dataAUX = dfData.format(sqldata);
            } catch (Exception e) {
                // Ignora se não tiver data
            }

            if (!idFiltroDosimetro.isEmpty()) {
                query3 += " WHERE dosimeter_id = ?";
                if (opcao_filtroData_buscar.isSelected()) {
                    query3 += " AND time_dos LIKE ?";
                }
            } else if (opcao_filtroData_buscar.isSelected()) {
                query3 += " WHERE time_dos LIKE ?";
            }

            pst = con.prepareStatement(query3);
            if (!idFiltroDosimetro.isEmpty()) {
                pst.setString(1, idFiltroDosimetro);
                if (opcao_filtroData_buscar.isSelected()) {
                    pst.setString(2, dataAUX + "%");
                }
            } else if (opcao_filtroData_buscar.isSelected()) {
                pst.setString(1, dataAUX + "%");
            }

            rs = pst.executeQuery();

            tabela_HistoricoDose_resultados.setDefaultRenderer(Object.class, centerRenderer);
            DefaultTableModel tm3 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
            tm3.setRowCount(0);

            df = new DecimalFormat("#,##0.000", symbols);

            while (rs.next()) {
                String dosimeterId = rs.getString("dosimeter_id");
                double hp10_dos = Double.parseDouble(rs.getString("hp10_dos"));
                double hp007_dos = Double.parseDouble(rs.getString("hp007_dos"));

                double eccHp10 = mapaEccHp10.getOrDefault(dosimeterId, 1.0);
                double eccHp007 = mapaEccHp007.getOrDefault(dosimeterId, 1.0);

                double hp10_mSv = hp10_dos * eccHp10 * rcf;
                double hp007_mSv = hp007_dos * eccHp007 * rcf;

                tm3.addRow(new Object[]{
                    rs.getString("time_dos"),
                    dosimeterId,
                    df.format(hp10_mSv),
                    df.format(hp007_mSv),
                    rs.getString("status_dos")
                });
            }

            rs.close();
            pst.close();

            // -----------------------------------------------------------
            // HISTORICO_BRANCO
            // -----------------------------------------------------------
            String query4 = "SELECT * FROM historico_branco";

            if (!idFiltroDosimetro.isEmpty()) {
                query4 += " WHERE dosimeter_id = ?";
                if (opcao_filtroData_buscar.isSelected()) {
                    query4 += " AND time_bg LIKE ?";
                }
            } else if (opcao_filtroData_buscar.isSelected()) {
                query4 += " WHERE time_bg LIKE ?";
            }

            pst = con.prepareStatement(query4);
            if (!idFiltroDosimetro.isEmpty()) {
                pst.setString(1, idFiltroDosimetro);
                if (opcao_filtroData_buscar.isSelected()) {
                    pst.setString(2, dataAUX + "%");
                }
            } else if (opcao_filtroData_buscar.isSelected()) {
                pst.setString(1, dataAUX + "%");
            }
            rs = pst.executeQuery();

            tabela_HistoricoBranco_resultados.setDefaultRenderer(Object.class, centerRenderer);
            DefaultTableModel tm4 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
            tm4.setRowCount(0);

            while (rs.next()) {
                String dosimeterId = rs.getString("dosimeter_id");
                double hp10_bg = Double.parseDouble(rs.getString("hp10_bg"));
                double hp007_bg = Double.parseDouble(rs.getString("hp007_bg"));

                double eccHp10 = mapaEccHp10.getOrDefault(dosimeterId, 1.0);
                double eccHp007 = mapaEccHp007.getOrDefault(dosimeterId, 1.0);

                double hp10_bg_mSv = hp10_bg * eccHp10 * rcf;
                double hp007_bg_mSv = hp007_bg * eccHp007 * rcf;

                tm4.addRow(new Object[]{
                    rs.getString("time_bg"),
                    dosimeterId,
                    df.format(hp10_bg_mSv),
                    df.format(hp007_bg_mSv),
                    rs.getString("status_bg")
                });
            }

            rs.close();
            pst.close();

        } catch (SQLException se) {
            System.out.println("Erro de conexão com o banco: " + se.getMessage());
        } catch (ClassNotFoundException ce) {
            System.out.println("Driver JDBC não encontrado: " + ce.getMessage());
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
                if (pst != null) {
                    pst.close();
                }
                if (con != null) {
                    con.close();
                }
            } catch (SQLException e) {
                System.out.println("Erro ao fechar conexão: " + e.getMessage());
            }
        }
    }

    public void apagarCamposTabelas() {
        DefaultTableModel model;

        model = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
        model.setRowCount(0);

        model = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
        model.setRowCount(0);

        model = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
        model.setRowCount(0);

        model = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
        model.setRowCount(0);
    }

    public void cadastrarDados() {
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");

        try {
            Class.forName(DRIVER);
            con = DriverManager.getConnection(URL, USER, PASS);

            if (tipoRegistro_cadastrar.getSelectedIndex() == 0) {
                // Cadastro dosímetro
                if (idDosimetro_cadastrar.getText().isEmpty() || eccHp10_cadastrar.getText().isEmpty() || eccHp007_cadastrar.getText().isEmpty()) {
                    JOptionPane.showMessageDialog(null, "All fields are required!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                java.util.Date dataInicio = dataInicioDosimetro_cadastrar.getDate();
                java.util.Date dataFim = dataFimDosimetro_cadastrar.getDate();

                if (dataInicio == null) {
                    JOptionPane.showMessageDialog(null, "No start date specified!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                String id = idDosimetro_cadastrar.getText();
                String hp10 = eccHp10_cadastrar.getText().replace(',', '.');
                String hp007 = eccHp007_cadastrar.getText().replace(',', '.');
                String beginDate = df.format(dataInicio);
                String endDate = (dataFim != null) ? df.format(dataFim) : null;

                String checkQuery = "SELECT 1 FROM ecc_dosimetros WHERE dosimeter_id = ?";
                String insertQuery = "INSERT INTO ecc_dosimetros(dosimeter_id, ecc_hp10, ecc_hp007, begin_date, end_date) VALUES (?, ?, ?, ?, ?)";

                if (!registroExiste(checkQuery, id)) {
                    try (PreparedStatement pstInsert = con.prepareStatement(insertQuery)) {
                        pstInsert.setString(1, id);
                        pstInsert.setString(2, hp10);
                        pstInsert.setString(3, hp007);
                        pstInsert.setString(4, beginDate);
                        if (endDate != null) {
                            pstInsert.setString(5, endDate);
                        } else {
                            pstInsert.setNull(5, Types.DATE);
                        }

                        if (pstInsert.executeUpdate() == 1) {
                            JOptionPane.showMessageDialog(null, "Dosimeter inserted successfully!", "System message", JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            JOptionPane.showMessageDialog(null, "Failed to register dosimeter!", "System message", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                } else {
                    JOptionPane.showMessageDialog(null, "Dosimeter already registered!", "System message", JOptionPane.INFORMATION_MESSAGE);
                }

            } else if (tipoRegistro_cadastrar.getSelectedIndex() == 1) {
                // Cadastro leitora
                if (idLeitora_cadastrar.getText().isEmpty() || rcfLeitora_cadastrar.getText().isEmpty() || estadoLeitora_cadastrar.getSelectedIndex() == 0) {
                    JOptionPane.showMessageDialog(null, "All fields are required!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                java.util.Date dataInicio = dataInicioLeitora_cadastrar.getDate();
                java.util.Date dataFim = dataFimLeitora_cadastrar.getDate();

                if (dataInicio == null) {
                    JOptionPane.showMessageDialog(null, "No start date specified!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                String id = idLeitora_cadastrar.getText();
                String rcf = rcfLeitora_cadastrar.getText().replace(',', '.');
                String estado = (estadoLeitora_cadastrar.getSelectedIndex() == 1) ? "Yes" : "No";
                String beginDate = df.format(dataInicio);
                String endDate = (dataFim != null) ? df.format(dataFim) : null;

                String checkQuery = "SELECT 1 FROM leitoras_osl WHERE reader_id = ?";
                String insertQuery = "INSERT INTO leitoras_osl(reader_id, reader_rcf, reader_active, begin_date, end_date) VALUES (?, ?, ?, ?, ?)";

                if (!registroExiste(checkQuery, id)) {
                    try (PreparedStatement pstInsert = con.prepareStatement(insertQuery)) {
                        pstInsert.setString(1, id);
                        pstInsert.setString(2, rcf);
                        pstInsert.setString(3, estado);
                        pstInsert.setString(4, beginDate);
                        if (endDate != null) {
                            pstInsert.setString(5, endDate);
                        } else {
                            pstInsert.setNull(5, Types.DATE);
                        }

                        if (pstInsert.executeUpdate() == 1) {
                            JOptionPane.showMessageDialog(null, "Reader inserted successfully!", "System message", JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            JOptionPane.showMessageDialog(null, "Failed to register reader!", "System message", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                } else {
                    JOptionPane.showMessageDialog(null, "Reader already registered!", "System message", JOptionPane.INFORMATION_MESSAGE);
                }
            }

        } catch (SQLException | ClassNotFoundException ex) {
            JOptionPane.showMessageDialog(null, "Database error: " + ex.getMessage(), "System message", JOptionPane.ERROR_MESSAGE);
        } finally {
            try {
                if (con != null) {
                    con.close();
                }
            } catch (SQLException e) {
                System.out.println("Failed to close connection: " + e.getMessage());
            }
        }
    }

    // Função auxiliar para verificar se registro já existe
    private boolean registroExiste(String query, String id) throws SQLException {
        try (PreparedStatement pst = con.prepareStatement(query)) {
            pst.setString(1, id);
            try (ResultSet rs = pst.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void atualizarDados() {
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");

        try {
            Class.forName(DRIVER);
            con = DriverManager.getConnection(URL, USER, PASS);

            // Atualizar dosímetro
            if (tipoRegistro_atualizar.getSelectedIndex() == 0) {
                if (idDosimetro_atualizar.getText().isEmpty() || eccHp10_atualizar.getText().isEmpty()
                        || eccHp007_atualizar.getText().isEmpty()) {
                    JOptionPane.showMessageDialog(null, "Fill all fields!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                java.util.Date dataInicio = dataInicioDosimetro_atualizar.getDate();
                java.util.Date dataFim = dataFimDosimetro_atualizar.getDate();

                if (dataInicio == null) {
                    JOptionPane.showMessageDialog(null, "Start date is required!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                String query = "UPDATE ecc_dosimetros SET ecc_hp10 = ?, ecc_hp007 = ?, begin_date = ?, end_date = ? WHERE dosimeter_id = ?";
                try (PreparedStatement pst = con.prepareStatement(query)) {
                    pst.setString(1, eccHp10_atualizar.getText().replace(',', '.'));
                    pst.setString(2, eccHp007_atualizar.getText().replace(',', '.'));
                    pst.setString(3, df.format(dataInicio));

                    if (dataFim != null) {
                        pst.setString(4, df.format(dataFim));
                    } else {
                        pst.setNull(4, Types.DATE);
                    }

                    pst.setString(5, idDosimetro_atualizar.getText());

                    int r = pst.executeUpdate();
                    if (r == 1) {
                        JOptionPane.showMessageDialog(null, "Dosimeter updated successfully!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(null, "Dosimeter not found!", "System message", JOptionPane.WARNING_MESSAGE);
                    }
                }
            } // Atualizar leitora
            else if (tipoRegistro_atualizar.getSelectedIndex() == 1) {
                if (idLeitora_atualizar.getText().isEmpty() || rcfLeitora_atualizar.getText().isEmpty()
                        || estadoLeitora_atualizar.getSelectedIndex() == 0) {
                    JOptionPane.showMessageDialog(null, "Fill all fields!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                java.util.Date dataInicio = dataInicioLeitora_atualizar.getDate();
                java.util.Date dataFim = dataFimLeitora_atualizar.getDate();

                if (dataInicio == null) {
                    JOptionPane.showMessageDialog(null, "Start date is required!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                String estado = (estadoLeitora_atualizar.getSelectedIndex() == 1) ? "Yes" : "No";

                String query = "UPDATE leitoras_osl SET reader_rcf = ?, reader_active = ?, begin_date = ?, end_date = ? WHERE reader_id = ?";
                try (PreparedStatement pst = con.prepareStatement(query)) {
                    pst.setString(1, rcfLeitora_atualizar.getText().replace(',', '.'));
                    pst.setString(2, estado);
                    pst.setString(3, df.format(dataInicio));

                    if (dataFim != null) {
                        pst.setString(4, df.format(dataFim));
                    } else {
                        pst.setNull(4, Types.DATE);
                    }

                    pst.setString(5, idLeitora_atualizar.getText());

                    int r = pst.executeUpdate();
                    if (r == 1) {
                        JOptionPane.showMessageDialog(null, "Reader updated successfully!", "System message", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(null, "Reader not found!", "System message", JOptionPane.WARNING_MESSAGE);
                    }
                }
            }

        } catch (ClassNotFoundException | SQLException e) {
            JOptionPane.showMessageDialog(null, "Error updating data: " + e.getMessage(), "System message", JOptionPane.ERROR_MESSAGE);
        } finally {
            try {
                if (con != null) {
                    con.close();
                }
            } catch (SQLException e) {
                System.out.println("Failed to close DB: " + e.getMessage());
            }
        }
    }

    public void deletarDados(int numTabela) {
        ImageIcon caminhoIcon = new ImageIcon("C:/OSLMeter3001A_V3.0/src/ImagensPNG/excluir_32x32.png");
        int painel = painel_Resultados.getSelectedIndex(); // 3 = Deletar

        if (painel != 3) {
            JOptionPane.showMessageDialog(null, "Selecione o painel de exclusão!",
                    "System message", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        boolean usarFiltroData = opcao_filtroData_deletar.isSelected();
        Date dataFiltro = filtroData_deletar.getDate();
        String idParaDeletar = id_pesquisar_deletar.getText().trim();

        Connection con = null;

        try {
            Class.forName(DRIVER);
            con = DriverManager.getConnection(URL, USER, PASS);

            String nomeTabelaBanco;
            String campoChave;
            String campoDataFiltro;
            boolean chaveString = false;

            switch (numTabela) {
                case 1:
                    nomeTabelaBanco = "leitoras_osl";
                    campoChave = "reader_id";
                    campoDataFiltro = "begin_date";
                    chaveString = true;
                    break;
                case 2:
                    nomeTabelaBanco = "ecc_dosimetros";
                    campoChave = "dosimeter_id";
                    campoDataFiltro = "begin_date";
                    chaveString = false;
                    break;
                case 3:
                    nomeTabelaBanco = "historico_dose";
                    campoChave = "dosimeter_id";
                    campoDataFiltro = "time_dos";
                    chaveString = false;
                    break;
                case 4:
                    nomeTabelaBanco = "historico_branco";
                    campoChave = "dosimeter_id";
                    campoDataFiltro = "time_bg";
                    chaveString = false;
                    break;
                default:
                    JOptionPane.showMessageDialog(null, "Tipo de tabela inválido!",
                            "System message", JOptionPane.WARNING_MESSAGE);
                    return;
            }

            // Se filtro de data ativo: deletar por id + data
            if (usarFiltroData) {
                if (dataFiltro == null) {
                    JOptionPane.showMessageDialog(null, "Selecione uma data para filtro de exclusão!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                if (idParaDeletar.isEmpty()) {
                    JOptionPane.showMessageDialog(null, "Informe um ID para deletar!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                String sqlVerifica = "SELECT COUNT(*) FROM " + nomeTabelaBanco + " WHERE " + campoChave + " = ? AND "
                        + campoDataFiltro + " BETWEEN ? AND ?";
                String sqlDelete = "DELETE FROM " + nomeTabelaBanco + " WHERE " + campoChave + " = ? AND "
                        + campoDataFiltro + " BETWEEN ? AND ?";

                try (PreparedStatement pstVerifica = con.prepareStatement(sqlVerifica)) {
                    Calendar calInicio = Calendar.getInstance();
                    calInicio.setTime(dataFiltro);
                    calInicio.set(Calendar.HOUR_OF_DAY, 0);
                    calInicio.set(Calendar.MINUTE, 0);
                    calInicio.set(Calendar.SECOND, 0);
                    calInicio.set(Calendar.MILLISECOND, 0);
                    Timestamp tsInicio = new Timestamp(calInicio.getTimeInMillis());

                    Calendar calFim = Calendar.getInstance();
                    calFim.setTime(dataFiltro);
                    calFim.set(Calendar.HOUR_OF_DAY, 23);
                    calFim.set(Calendar.MINUTE, 59);
                    calFim.set(Calendar.SECOND, 59);
                    calFim.set(Calendar.MILLISECOND, 999);
                    Timestamp tsFim = new Timestamp(calFim.getTimeInMillis());

                    if (chaveString) {
                        pstVerifica.setString(1, idParaDeletar);
                    } else {
                        pstVerifica.setInt(1, Integer.parseInt(idParaDeletar));
                    }
                    pstVerifica.setTimestamp(2, tsInicio);
                    pstVerifica.setTimestamp(3, tsFim);

                    ResultSet rs = pstVerifica.executeQuery();
                    rs.next();
                    int count = rs.getInt(1);
                    rs.close();

                    if (count == 0) {
                        JOptionPane.showMessageDialog(null, "Nenhum registro encontrado para o ID e data selecionados.",
                                "Aviso", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }

                    int confirm = JOptionPane.showConfirmDialog(null,
                            "Tem certeza que deseja deletar " + count + " registro(s)?",
                            "Confirmação",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.QUESTION_MESSAGE,
                            caminhoIcon);

                    if (confirm != JOptionPane.YES_OPTION) {
                        return;
                    }

                    try (PreparedStatement pstDelete = con.prepareStatement(sqlDelete)) {
                        if (chaveString) {
                            pstDelete.setString(1, idParaDeletar);
                        } else {
                            pstDelete.setInt(1, Integer.parseInt(idParaDeletar));
                        }
                        pstDelete.setTimestamp(2, tsInicio);
                        pstDelete.setTimestamp(3, tsFim);

                        int r = pstDelete.executeUpdate();
                        if (r > 0) {
                            JOptionPane.showMessageDialog(null, r + " registro(s) deletado(s) com sucesso!",
                                    "Sucesso", JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            JOptionPane.showMessageDialog(null, "Falha ao deletar os registros.",
                                    "Erro", JOptionPane.ERROR_MESSAGE);
                        }
                    }

                }
            } else {
                // filtro data não ativo

                // Se id preenchido, deletar por id
                if (!idParaDeletar.isEmpty()) {
                    String sqlVerifica = "SELECT COUNT(*) FROM " + nomeTabelaBanco + " WHERE " + campoChave + " = ?";
                    String sqlDelete = "DELETE FROM " + nomeTabelaBanco + " WHERE " + campoChave + " = ?";

                    try (PreparedStatement pstVerifica = con.prepareStatement(sqlVerifica)) {
                        if (chaveString) {
                            pstVerifica.setString(1, idParaDeletar);
                        } else {
                            pstVerifica.setInt(1, Integer.parseInt(idParaDeletar));
                        }

                        ResultSet rs = pstVerifica.executeQuery();
                        rs.next();
                        int count = rs.getInt(1);
                        rs.close();

                        if (count == 0) {
                            JOptionPane.showMessageDialog(null, "Nenhum registro encontrado para o ID informado.",
                                    "Aviso", JOptionPane.INFORMATION_MESSAGE);
                            return;
                        }

                        int confirm = JOptionPane.showConfirmDialog(null,
                                "Tem certeza que deseja deletar " + count + " registro(s)?",
                                "Confirmação",
                                JOptionPane.YES_NO_OPTION,
                                JOptionPane.QUESTION_MESSAGE,
                                caminhoIcon);

                        if (confirm != JOptionPane.YES_OPTION) {
                            return;
                        }

                        try (PreparedStatement pstDelete = con.prepareStatement(sqlDelete)) {
                            if (chaveString) {
                                pstDelete.setString(1, idParaDeletar);
                            } else {
                                pstDelete.setInt(1, Integer.parseInt(idParaDeletar));
                            }

                            int r = pstDelete.executeUpdate();
                            if (r > 0) {
                                JOptionPane.showMessageDialog(null, r + " registro(s) deletado(s) com sucesso!",
                                        "Sucesso", JOptionPane.INFORMATION_MESSAGE);
                            } else {
                                JOptionPane.showMessageDialog(null, "Falha ao deletar os registros.",
                                        "Erro", JOptionPane.ERROR_MESSAGE);
                            }
                        }
                    }

                } else {
                    // Se não tem id preenchido, deletar pelas linhas selecionadas na tabela
                    JTable tabela;
                    int colunaChave;
                    switch (numTabela) {
                        case 1:
                            tabela = tabela_RcfReader_resultados;
                            colunaChave = 0;
                            chaveString = true;
                            break;
                        case 2:
                            tabela = tabela_EccDosimetros_resultados;
                            colunaChave = 0;
                            chaveString = false;
                            break;
                        case 3:
                            tabela = tabela_HistoricoDose_resultados;
                            colunaChave = 1;
                            chaveString = false;
                            break;
                        case 4:
                            tabela = tabela_HistoricoBranco_resultados;
                            colunaChave = 1;
                            chaveString = false;
                            break;
                        default:
                            JOptionPane.showMessageDialog(null, "Tipo de tabela inválido!",
                                    "System message", JOptionPane.WARNING_MESSAGE);
                            return;
                    }

                    int[] selectedRows = tabela.getSelectedRows();
                    if (selectedRows.length == 0) {
                        JOptionPane.showMessageDialog(null, "Selecione uma ou mais linhas para deletar!",
                                "System message", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }

                    int totalDeletados = 0;
                    int totalSelecionados = selectedRows.length;

                    int confirm = JOptionPane.showConfirmDialog(null,
                            "Tem certeza que deseja deletar " + totalSelecionados + " registro(s)?",
                            "Confirmação",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.QUESTION_MESSAGE,
                            caminhoIcon);

                    if (confirm != JOptionPane.YES_OPTION) {
                        return;
                    }

                    String sqlDelete = "DELETE FROM " + nomeTabelaBanco + " WHERE " + campoChave + " = ?";

                    for (int row : selectedRows) {
                        Object chaveValorObj = tabela.getModel().getValueAt(row, colunaChave);
                        if (chaveValorObj == null) {
                            continue;
                        }

                        String chaveValor = chaveValorObj.toString().trim();
                        if (chaveValor.isEmpty()) {
                            continue;
                        }

                        try (PreparedStatement pstDelete = con.prepareStatement(sqlDelete)) {
                            if (chaveString) {
                                pstDelete.setString(1, chaveValor);
                            } else {
                                pstDelete.setInt(1, Integer.parseInt(chaveValor));
                            }
                            int r = pstDelete.executeUpdate();
                            if (r > 0) {
                                totalDeletados++;
                            }
                        } catch (NumberFormatException nfe) {
                            System.out.println("ID inválido para exclusão: " + chaveValor);
                        }
                    }

                    if (totalDeletados > 0) {
                        JOptionPane.showMessageDialog(null, totalDeletados + " registro(s) deletado(s) com sucesso!",
                                "Sucesso", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(null, "Nenhum registro foi deletado!",
                                "Aviso", JOptionPane.WARNING_MESSAGE);
                    }
                }
            }

        } catch (ClassNotFoundException | SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Erro ao deletar dados: " + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        } finally {
            try {
                if (con != null) {
                    con.close();
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public void pesquisarDados() {
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);

        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
        java.util.Date data;
        java.sql.Date sqldata;
        String dataAUX = "";

        // 0 = Inserir, 1 = Atualizar, 2 = Pesquisar, 3 = Deletar
        int painel = painel_Resultados.getSelectedIndex();

        if (painel == 2) {  // painel Pesquisar
            if (!opcao_filtroData_buscar.isSelected()) {
                // pesquisar sem filtro data 
                if (id_pesquisar_buscar.getText().equals("")) {
                    JOptionPane.showMessageDialog(null, "Write dosimeter id or reader id!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    // pesquisar dosimetro no BD
                    if (tipoRegistro_buscar.getSelectedIndex() == 0) {
                        String IDAtual = id_pesquisar_buscar.getText();
                        if (IDAtual.length() == 10) {
                            id_pesquisar_buscar.setText(IDAtual.substring(0, 10));

                            try {
                                Class.forName(DRIVER);
                                con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id dosimetro [tabela ecc_dosimetros]
                                // -----------------------------------------------------------------
                                String query = "SELECT * FROM ecc_dosimetros "
                                        + "WHERE dosimeter_id LIKE ?";
                                pst = con.prepareStatement(query);
                                pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                rs = pst.executeQuery();

                                tabela_EccDosimetros_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
                                tm.setRowCount(0);

                                if (!rs.next()) {
                                    JOptionPane.showMessageDialog(null, "Dosimeter not found!",
                                            "System message", JOptionPane.INFORMATION_MESSAGE);
                                    apagarCamposTabelas();

                                } else {
                                    rs = pst.executeQuery();
                                    while (rs.next()) {
                                        Object obj[] = {rs.getInt("dosimeter_id"), rs.getString("ecc_hp10"), rs.getString("ecc_hp007"),
                                            rs.getString("begin_date"), rs.getString("end_date")};
                                        tm.addRow(obj);
                                    }
                                }
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id dosimetro [tabela historico_dose]
                                // -----------------------------------------------------------------
                                String query2 = "SELECT * FROM historico_dose "
                                        + "WHERE dosimeter_id LIKE ?";
                                pst = con.prepareStatement(query2);
                                pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                rs = pst.executeQuery();

                                tabela_HistoricoDose_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm2 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
                                tm2.setRowCount(0);

                                while (rs.next()) {
                                    Object obj[] = {rs.getString("time_dos"), rs.getString("dosimeter_id"), rs.getString("hp10_dos"),
                                        rs.getString("hp007_dos"), rs.getString("status_dos")};
                                    tm2.addRow(obj);
                                }
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id dosimetro [tabela historico_branco]
                                // -----------------------------------------------------------------
                                String query3 = "SELECT * FROM historico_branco "
                                        + "WHERE dosimeter_id LIKE ?";
                                pst = con.prepareStatement(query3);
                                pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                rs = pst.executeQuery();

                                tabela_HistoricoBranco_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm3 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
                                tm3.setRowCount(0);

                                while (rs.next()) {
                                    Object obj[] = {rs.getString("time_bg"), rs.getString("dosimeter_id"), rs.getString("hp10_bg"),
                                        rs.getString("hp007_bg"), rs.getString("status_bg")};
                                    tm3.addRow(obj);
                                }
                                // -----------------------------------------------------------------
                                id_pesquisar_buscar.setText(""); // limpar o campo de pesquisa
                            } catch (SQLException se) {
                                System.out.println("DB connection failed: " + se);
                            } catch (ClassNotFoundException ce) {
                                System.out.println("DB Driver Failure: " + ce);
                            } finally {
                                try {
                                    if (rs != null) {
                                        rs.close();
                                    }
                                    if (pst != null) {
                                        pst.close();
                                    }
                                    if (con != null) {
                                        con.close();
                                    }
                                } catch (SQLException e) {
                                    System.out.println("Failed to close DB: " + e);
                                }
                            }
                        } else {
                            JOptionPane.showMessageDialog(null, "Change register type!",
                                    "System message", JOptionPane.ERROR_MESSAGE);
                        }
                    }

                    // pesquisar leitora no BD
                    if (tipoRegistro_buscar.getSelectedIndex() == 1) {
                        try {
                            Class.forName(DRIVER);
                            con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                            // -----------------------------------------------------------------
                            // pesquisar com filtro id leitora [tabela leitoras_osl]
                            // -----------------------------------------------------------------
                            String query = "SELECT * FROM leitoras_osl "
                                    + "WHERE reader_id LIKE ?";
                            pst = con.prepareStatement(query);
                            pst.setString(1, id_pesquisar_buscar.getText() + "%");
                            rs = pst.executeQuery();

                            tabela_RcfReader_resultados.setDefaultRenderer(String.class, centerRenderer);
                            DefaultTableModel tm = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
                            tm.setRowCount(0);

                            if (!rs.next()) {
                                JOptionPane.showMessageDialog(null, "Reader not found!",
                                        "System message", JOptionPane.INFORMATION_MESSAGE);
                                apagarCamposTabelas();
                                id_pesquisar_buscar.setText("");
                            } else {
                                rs = pst.executeQuery();
                                while (rs.next()) {
                                    Object obj[] = {rs.getString("reader_id"), rs.getString("reader_rcf"), rs.getString("reader_active"),
                                        rs.getString("begin_date"), rs.getString("end_date")};
                                    tm.addRow(obj);
                                }
                            }
                            id_pesquisar_buscar.setText(""); // limpar o campo de pesquisa

                        } catch (SQLException se) {
                            System.out.println("DB connection failed: " + se);
                        } catch (ClassNotFoundException ce) {
                            System.out.println("DB Driver Failure: " + ce);
                        } finally {
                            try {
                                if (rs != null) {
                                    rs.close();
                                }
                                if (pst != null) {
                                    pst.close();
                                }
                                if (con != null) {
                                    con.close();
                                }
                            } catch (SQLException e) {
                                System.out.println("Failed to close DB: " + e);
                            }
                        }
                    }
                }
            } else {
                // ---------------- pesquisar com filtro data ----------------
                if (id_pesquisar_buscar.getText().equals("")) {
                    JOptionPane.showMessageDialog(null, "Write dosimeter id or reader id!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    // pesquisar dosimetro no BD
                    if (tipoRegistro_buscar.getSelectedIndex() == 0) {
                        String IDAtual = id_pesquisar_buscar.getText();
                        if (IDAtual.length() == 10) {
                            id_pesquisar_buscar.setText(IDAtual.substring(0, 10));

                            //-----------------
                            data = filtroData_buscar.getDate();
                            if (data != null) {
                                // filtro com data 
                                sqldata = new java.sql.Date(data.getTime());
                                dataAUX = df.format(sqldata);
                                //System.out.println(dataAUX);

                                try {
                                    Class.forName(DRIVER);
                                    con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                                    // -----------------------------------------------------------------
                                    // pesquisar com filtro id dosimetro [tabela ecc_dosimetros]
                                    // -----------------------------------------------------------------
                                    String query = "SELECT * FROM ecc_dosimetros "
                                            + "WHERE dosimeter_id LIKE ? AND begin_date LIKE ?";
                                    pst = con.prepareStatement(query);
                                    pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                    pst.setString(2, dataAUX + "%");
                                    rs = pst.executeQuery();

                                    tabela_EccDosimetros_resultados.setDefaultRenderer(String.class, centerRenderer);
                                    DefaultTableModel tm = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
                                    tm.setRowCount(0);

                                    if (!rs.next()) {
                                        JOptionPane.showMessageDialog(null, "Dosimeter not found!",
                                                "System message", JOptionPane.INFORMATION_MESSAGE);
                                        apagarCamposTabelas();

                                    } else {
                                        rs = pst.executeQuery();
                                        while (rs.next()) {
                                            Object obj[] = {rs.getInt("dosimeter_id"), rs.getString("ecc_hp10"), rs.getString("ecc_hp007"),
                                                rs.getString("begin_date"), rs.getString("end_date")};
                                            tm.addRow(obj);
                                        }
                                    }
                                    // -----------------------------------------------------------------
                                    // pesquisar com filtro id dosimetro [tabela historico_dose]
                                    // -----------------------------------------------------------------
                                    String query2 = "SELECT * FROM historico_dose "
                                            + "WHERE dosimeter_id LIKE ? AND time_dos LIKE ?";
                                    pst = con.prepareStatement(query2);
                                    pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                    pst.setString(2, dataAUX + "%");
                                    rs = pst.executeQuery();

                                    tabela_HistoricoDose_resultados.setDefaultRenderer(String.class, centerRenderer);
                                    DefaultTableModel tm2 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
                                    tm2.setRowCount(0);

                                    while (rs.next()) {
                                        Object obj[] = {rs.getString("time_dos"), rs.getString("dosimeter_id"), rs.getString("hp10_dos"),
                                            rs.getString("hp007_dos"), rs.getString("status_dos")};
                                        tm2.addRow(obj);
                                    }
                                    // -----------------------------------------------------------------
                                    // pesquisar com filtro id dosimetro [tabela historico_branco]
                                    // -----------------------------------------------------------------
                                    String query3 = "SELECT * FROM historico_branco "
                                            + "WHERE dosimeter_id LIKE ? AND time_bg LIKE ?";
                                    pst = con.prepareStatement(query3);
                                    pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                    pst.setString(2, dataAUX + "%");
                                    rs = pst.executeQuery();

                                    tabela_HistoricoBranco_resultados.setDefaultRenderer(String.class, centerRenderer);
                                    DefaultTableModel tm3 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
                                    tm3.setRowCount(0);

                                    while (rs.next()) {
                                        Object obj[] = {rs.getString("time_bg"), rs.getString("dosimeter_id"), rs.getString("hp10_bg"),
                                            rs.getString("hp007_bg"), rs.getString("status_bg")};
                                        tm3.addRow(obj);
                                    }
                                    // -----------------------------------------------------------------
                                    id_pesquisar_buscar.setText(""); // limpar o campo de pesquisa
                                } catch (SQLException se) {
                                    System.out.println("DB connection failed: " + se);
                                } catch (ClassNotFoundException ce) {
                                    System.out.println("DB Driver Failure: " + ce);
                                } finally {
                                    try {
                                        if (rs != null) {
                                            rs.close();
                                        }
                                        if (pst != null) {
                                            pst.close();
                                        }
                                        if (con != null) {
                                            con.close();
                                        }
                                    } catch (SQLException e) {
                                        System.out.println("Failed to close DB: " + e);
                                    }
                                }
                            } else {
                                JOptionPane.showMessageDialog(null, "No date specified!",
                                        "System message", JOptionPane.INFORMATION_MESSAGE);
                            }
                        } else {
                            JOptionPane.showMessageDialog(null, "Change register type!",
                                    "System message", JOptionPane.ERROR_MESSAGE);
                        }
                    }

                    // pesquisar leitora no BD
                    if (tipoRegistro_buscar.getSelectedIndex() == 1) {
                        //-----------------
                        data = filtroData_buscar.getDate();
                        if (data != null) {
                            // filtro com data 
                            sqldata = new java.sql.Date(data.getTime());
                            dataAUX = df.format(sqldata);
                            //System.out.println(dataAUX);

                            try {
                                Class.forName(DRIVER);
                                con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id leitora [tabela leitoras_osl]
                                // -----------------------------------------------------------------
                                String query = "SELECT * FROM leitoras_osl "
                                        + "WHERE reader_id LIKE ? AND begin_date LIKE ?";
                                pst = con.prepareStatement(query);
                                pst.setString(1, id_pesquisar_buscar.getText() + "%");
                                pst.setString(2, dataAUX + "%");
                                rs = pst.executeQuery();

                                tabela_RcfReader_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
                                tm.setRowCount(0);

                                if (!rs.next()) {
                                    JOptionPane.showMessageDialog(null, "Reader not found!",
                                            "System message", JOptionPane.INFORMATION_MESSAGE);
                                    apagarCamposTabelas();
                                    id_pesquisar_buscar.setText("");
                                } else {
                                    rs = pst.executeQuery();
                                    while (rs.next()) {
                                        Object obj[] = {rs.getString("reader_id"), rs.getString("reader_rcf"), rs.getString("reader_active"),
                                            rs.getString("begin_date"), rs.getString("end_date")};
                                        tm.addRow(obj);
                                    }
                                }
                                id_pesquisar_buscar.setText(""); // limpar o campo de pesquisa

                            } catch (SQLException se) {
                                System.out.println("DB connection failed: " + se);
                            } catch (ClassNotFoundException ce) {
                                System.out.println("DB Driver Failure: " + ce);
                            } finally {
                                try {
                                    if (rs != null) {
                                        rs.close();
                                    }
                                    if (pst != null) {
                                        pst.close();
                                    }
                                    if (con != null) {
                                        con.close();
                                    }
                                } catch (SQLException e) {
                                    System.out.println("Failed to close DB: " + e);
                                }
                            }
                        } else {
                            JOptionPane.showMessageDialog(null, "No date specified!",
                                    "System message", JOptionPane.INFORMATION_MESSAGE);
                        }
                    }
                }
            }

        } else if (painel == 3) {  // painel Deletar
            if (!opcao_filtroData_deletar.isSelected()) {
                // pesquisar sem filtro data 
                if (id_pesquisar_deletar.getText().equals("")) {
                    JOptionPane.showMessageDialog(null, "Write dosimeter id or reader id!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    // pesquisar dosimetro no BD
                    if (tipoRegistro_deletar.getSelectedIndex() == 0) {

                        String IDAtual = id_pesquisar_deletar.getText();
                        if (IDAtual.length() == 10) {
                            id_pesquisar_deletar.setText(IDAtual.substring(0, 10));

                            try {
                                Class.forName(DRIVER);
                                con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id dosimetro [tabela ecc_dosimetros]
                                // -----------------------------------------------------------------
                                String query = "SELECT * FROM ecc_dosimetros "
                                        + "WHERE dosimeter_id LIKE ?";
                                pst = con.prepareStatement(query);
                                pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                rs = pst.executeQuery();

                                tabela_EccDosimetros_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
                                tm.setRowCount(0);

                                if (!rs.next()) {
                                    JOptionPane.showMessageDialog(null, "Dosimeter not found!",
                                            "System message", JOptionPane.INFORMATION_MESSAGE);
                                    apagarCamposTabelas();
                                    id_pesquisar_deletar.setText("");
                                } else {
                                    rs = pst.executeQuery();
                                    while (rs.next()) {
                                        Object obj[] = {rs.getInt("dosimeter_id"), rs.getString("ecc_hp10"), rs.getString("ecc_hp007"),
                                            rs.getString("begin_date"), rs.getString("end_date")};
                                        tm.addRow(obj);
                                    }
                                }
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id dosimetro [tabela historico_dose]
                                // -----------------------------------------------------------------
                                String query2 = "SELECT * FROM historico_dose "
                                        + "WHERE dosimeter_id LIKE ?";
                                pst = con.prepareStatement(query2);
                                pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                rs = pst.executeQuery();

                                tabela_HistoricoDose_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm2 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
                                tm2.setRowCount(0);

                                while (rs.next()) {
                                    Object obj[] = {rs.getString("time_dos"), rs.getString("dosimeter_id"), rs.getString("hp10_dos"),
                                        rs.getString("hp007_dos"), rs.getString("status_dos")};
                                    tm2.addRow(obj);
                                }
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id dosimetro [tabela historico_branco]
                                // -----------------------------------------------------------------
                                String query3 = "SELECT * FROM historico_branco "
                                        + "WHERE dosimeter_id LIKE ?";
                                pst = con.prepareStatement(query3);
                                pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                rs = pst.executeQuery();

                                tabela_HistoricoBranco_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm3 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
                                tm3.setRowCount(0);

                                while (rs.next()) {
                                    Object obj[] = {rs.getString("time_bg"), rs.getString("dosimeter_id"), rs.getString("hp10_bg"),
                                        rs.getString("hp007_bg"), rs.getString("status_bg")};
                                    tm3.addRow(obj);
                                }
                                // -----------------------------------------------------------------
                                id_pesquisar_deletar.setText(""); // limpar o campo de pesquisa
                            } catch (SQLException se) {
                                System.out.println("DB connection failed: " + se);
                            } catch (ClassNotFoundException ce) {
                                System.out.println("DB Driver Failure: " + ce);
                            } finally {
                                try {
                                    if (rs != null) {
                                        rs.close();
                                    }
                                    if (pst != null) {
                                        pst.close();
                                    }
                                    if (con != null) {
                                        con.close();
                                    }
                                } catch (SQLException e) {
                                    System.out.println("Failed to close DB: " + e);
                                }
                            }
                        } else {
                            JOptionPane.showMessageDialog(null, "Change register type!",
                                    "System message", JOptionPane.ERROR_MESSAGE);
                        }
                    }

                    // pesquisar leitora no BD
                    if (tipoRegistro_deletar.getSelectedIndex() == 1) {
                        try {
                            Class.forName(DRIVER);
                            con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                            // -----------------------------------------------------------------
                            // pesquisar com filtro id leitora [tabela leitoras_osl]
                            // -----------------------------------------------------------------
                            String query = "SELECT * FROM leitoras_osl "
                                    + "WHERE reader_id LIKE ?";
                            pst = con.prepareStatement(query);
                            pst.setString(1, id_pesquisar_deletar.getText() + "%");
                            rs = pst.executeQuery();

                            tabela_RcfReader_resultados.setDefaultRenderer(String.class, centerRenderer);
                            DefaultTableModel tm = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
                            tm.setRowCount(0);

                            if (!rs.next()) {
                                JOptionPane.showMessageDialog(null, "Reader not found!",
                                        "System message", JOptionPane.INFORMATION_MESSAGE);
                                apagarCamposTabelas();
                                id_pesquisar_deletar.setText("");
                            } else {
                                rs = pst.executeQuery();
                                while (rs.next()) {
                                    Object obj[] = {rs.getString("reader_id"), rs.getString("reader_rcf"), rs.getString("reader_active"),
                                        rs.getString("begin_date"), rs.getString("end_date")};
                                    tm.addRow(obj);
                                }
                            }
                            id_pesquisar_deletar.setText(""); // limpar o campo de pesquisa

                        } catch (SQLException se) {
                            System.out.println("DB connection failed: " + se);
                        } catch (ClassNotFoundException ce) {
                            System.out.println("DB Driver Failure: " + ce);
                        } finally {
                            try {
                                if (rs != null) {
                                    rs.close();
                                }
                                if (pst != null) {
                                    pst.close();
                                }
                                if (con != null) {
                                    con.close();
                                }
                            } catch (SQLException e) {
                                System.out.println("Failed to close DB: " + e);
                            }
                        }
                    }
                }
            } else {
                // ---------------- pesquisar com filtro data ---------------- 
                if (id_pesquisar_deletar.getText().equals("")) {
                    JOptionPane.showMessageDialog(null, "Write dosimeter id or reader id!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    // pesquisar dosimetro no BD
                    if (tipoRegistro_deletar.getSelectedIndex() == 0) {

                        String IDAtual = id_pesquisar_deletar.getText();
                        if (IDAtual.length() == 10) {
                            id_pesquisar_deletar.setText(IDAtual.substring(0, 10));

                            //-----------------
                            data = filtroData_deletar.getDate();
                            if (data != null) {
                                // filtro com data 
                                sqldata = new java.sql.Date(data.getTime());
                                dataAUX = df.format(sqldata);
                                //System.out.println(dataAUX);

                                try {
                                    Class.forName(DRIVER);
                                    con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                                    // -----------------------------------------------------------------
                                    // pesquisar com filtro id dosimetro [tabela ecc_dosimetros]
                                    // -----------------------------------------------------------------
                                    String query = "SELECT * FROM ecc_dosimetros "
                                            + "WHERE dosimeter_id LIKE ? AND begin_date LIKE ?";
                                    pst = con.prepareStatement(query);
                                    pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                    pst.setString(2, dataAUX + "%");
                                    rs = pst.executeQuery();

                                    tabela_EccDosimetros_resultados.setDefaultRenderer(String.class, centerRenderer);
                                    DefaultTableModel tm = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
                                    tm.setRowCount(0);

                                    if (!rs.next()) {
                                        JOptionPane.showMessageDialog(null, "Dosimeter not found!",
                                                "System message", JOptionPane.INFORMATION_MESSAGE);
                                        apagarCamposTabelas();
                                        id_pesquisar_deletar.setText("");
                                    } else {
                                        rs = pst.executeQuery();
                                        while (rs.next()) {
                                            Object obj[] = {rs.getInt("dosimeter_id"), rs.getString("ecc_hp10"), rs.getString("ecc_hp007"),
                                                rs.getString("begin_date"), rs.getString("end_date")};
                                            tm.addRow(obj);
                                        }
                                    }
                                    // -----------------------------------------------------------------
                                    // pesquisar com filtro id dosimetro [tabela historico_dose]
                                    // -----------------------------------------------------------------
                                    String query2 = "SELECT * FROM historico_dose "
                                            + "WHERE dosimeter_id LIKE ? AND time_dos LIKE ?";
                                    pst = con.prepareStatement(query2);
                                    pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                    pst.setString(2, dataAUX + "%");
                                    rs = pst.executeQuery();

                                    tabela_HistoricoDose_resultados.setDefaultRenderer(String.class, centerRenderer);
                                    DefaultTableModel tm2 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
                                    tm2.setRowCount(0);

                                    while (rs.next()) {
                                        Object obj[] = {rs.getString("time_dos"), rs.getString("dosimeter_id"), rs.getString("hp10_dos"),
                                            rs.getString("hp007_dos"), rs.getString("status_dos")};
                                        tm2.addRow(obj);
                                    }
                                    // -----------------------------------------------------------------
                                    // pesquisar com filtro id dosimetro [tabela historico_branco]
                                    // -----------------------------------------------------------------
                                    String query3 = "SELECT * FROM historico_branco "
                                            + "WHERE dosimeter_id LIKE ? AND time_bg LIKE ?";
                                    pst = con.prepareStatement(query3);
                                    pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                    pst.setString(2, dataAUX + "%");
                                    rs = pst.executeQuery();

                                    tabela_HistoricoBranco_resultados.setDefaultRenderer(String.class, centerRenderer);
                                    DefaultTableModel tm3 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
                                    tm3.setRowCount(0);

                                    while (rs.next()) {
                                        Object obj[] = {rs.getString("time_bg"), rs.getString("dosimeter_id"), rs.getString("hp10_bg"),
                                            rs.getString("hp007_bg"), rs.getString("status_bg")};
                                        tm3.addRow(obj);
                                    }
                                    // -----------------------------------------------------------------
                                    id_pesquisar_deletar.setText(""); // limpar o campo de pesquisa
                                } catch (SQLException se) {
                                    System.out.println("DB connection failed: " + se);
                                } catch (ClassNotFoundException ce) {
                                    System.out.println("DB Driver Failure: " + ce);
                                } finally {
                                    try {
                                        if (rs != null) {
                                            rs.close();
                                        }
                                        if (pst != null) {
                                            pst.close();
                                        }
                                        if (con != null) {
                                            con.close();
                                        }
                                    } catch (SQLException e) {
                                        System.out.println("Failed to close DB: " + e);
                                    }
                                }
                            } else {
                                JOptionPane.showMessageDialog(null, "No date specified!",
                                        "System message", JOptionPane.INFORMATION_MESSAGE);
                            }
                        } else {
                            JOptionPane.showMessageDialog(null, "Change register type!",
                                    "System message", JOptionPane.ERROR_MESSAGE);
                        }
                    }

                    // pesquisar leitora no BD
                    if (tipoRegistro_deletar.getSelectedIndex() == 1) {
                        //-----------------
                        data = filtroData_deletar.getDate();
                        if (data != null) {
                            // filtro com data 
                            sqldata = new java.sql.Date(data.getTime());
                            dataAUX = df.format(sqldata);
                            //System.out.println(dataAUX);

                            try {
                                Class.forName(DRIVER);
                                con = (Connection) DriverManager.getConnection(URL, USER, PASS);
                                // -----------------------------------------------------------------
                                // pesquisar com filtro id leitora [tabela leitoras_osl]
                                // -----------------------------------------------------------------
                                String query = "SELECT * FROM leitoras_osl "
                                        + "WHERE reader_id LIKE ? AND begin_date LIKE ?";
                                pst = con.prepareStatement(query);
                                pst.setString(1, id_pesquisar_deletar.getText() + "%");
                                pst.setString(2, dataAUX + "%");
                                rs = pst.executeQuery();

                                tabela_RcfReader_resultados.setDefaultRenderer(String.class, centerRenderer);
                                DefaultTableModel tm = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
                                tm.setRowCount(0);

                                if (!rs.next()) {
                                    JOptionPane.showMessageDialog(null, "Reader not found!",
                                            "System message", JOptionPane.INFORMATION_MESSAGE);
                                    apagarCamposTabelas();
                                    id_pesquisar_deletar.setText("");
                                } else {
                                    rs = pst.executeQuery();
                                    while (rs.next()) {
                                        Object obj[] = {rs.getString("reader_id"), rs.getString("reader_rcf"), rs.getString("reader_active"),
                                            rs.getString("begin_date"), rs.getString("end_date")};
                                        tm.addRow(obj);
                                    }
                                }
                                id_pesquisar_deletar.setText(""); // limpar o campo de pesquisa

                            } catch (SQLException se) {
                                System.out.println("DB connection failed: " + se);
                            } catch (ClassNotFoundException ce) {
                                System.out.println("DB Driver Failure: " + ce);
                            } finally {
                                try {
                                    if (rs != null) {
                                        rs.close();
                                    }
                                    if (pst != null) {
                                        pst.close();
                                    }
                                    if (con != null) {
                                        con.close();
                                    }
                                } catch (SQLException e) {
                                    System.out.println("Failed to close DB: " + e);
                                }
                            }
                        } else {
                            JOptionPane.showMessageDialog(null, "No date specified!",
                                    "System message", JOptionPane.INFORMATION_MESSAGE);
                        }
                    }
                }
            }
        }
    }

    public void pesquisarDadosFiltro() {
        if (!opcao_filtroData_buscar.isSelected()) {
            JOptionPane.showMessageDialog(null, "Marque a opção de filtro por data!",
                    "System message", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Date dataSelecionada = filtroData_buscar.getDate();
        if (dataSelecionada == null) {
            JOptionPane.showMessageDialog(null, "Selecione uma data!",
                    "System message", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String idTexto = id_pesquisar_buscar.getText().trim();
        if (idTexto.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Informe o ID!",
                    "System message", JOptionPane.WARNING_MESSAGE);
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        String dataFormatada = sdf.format(dataSelecionada);

        try {
            Class.forName(DRIVER);
            con = DriverManager.getConnection(URL, USER, PASS);

            // ----------------------------- ECC DOSIMETROS -----------------------------
            String sql1 = "SELECT * FROM ecc_dosimetros WHERE dosimeter_id = ? AND DATE(begin_date) = ?";
            try (PreparedStatement pst1 = con.prepareStatement(sql1)) {
                pst1.setInt(1, Integer.parseInt(idTexto));
                pst1.setString(2, dataFormatada);
                try (ResultSet rs1 = pst1.executeQuery()) {
                    DefaultTableModel model1 = (DefaultTableModel) tabela_EccDosimetros_resultados.getModel();
                    model1.setRowCount(0);
                    while (rs1.next()) {
                        model1.addRow(new Object[]{
                            rs1.getInt("dosimeter_id"),
                            rs1.getString("ecc_hp10"),
                            rs1.getString("ecc_hp007"),
                            rs1.getString("begin_date"),
                            rs1.getString("end_date")
                        });
                    }
                }
            }

            // ----------------------------- LEITORAS OSL -----------------------------
            String sql2 = "SELECT * FROM leitoras_osl WHERE reader_id = ? AND DATE(begin_date) = ?";
            try (PreparedStatement pst2 = con.prepareStatement(sql2)) {
                pst2.setString(1, idTexto);
                pst2.setString(2, dataFormatada);
                try (ResultSet rs2 = pst2.executeQuery()) {
                    DefaultTableModel model2 = (DefaultTableModel) tabela_RcfReader_resultados.getModel();
                    model2.setRowCount(0);
                    while (rs2.next()) {
                        model2.addRow(new Object[]{
                            rs2.getString("reader_id"),
                            rs2.getString("reader_rcf"),
                            rs2.getString("reader_active"),
                            rs2.getString("begin_date"),
                            rs2.getString("end_date")
                        });
                    }
                }
            }

            // ----------------------------- HISTORICO DOSE -----------------------------
            String sql3 = "SELECT * FROM historico_dose WHERE dosimeter_id = ? AND DATE(time_dos) = ?";
            try (PreparedStatement pst3 = con.prepareStatement(sql3)) {
                pst3.setInt(1, Integer.parseInt(idTexto));
                pst3.setString(2, dataFormatada);
                try (ResultSet rs3 = pst3.executeQuery()) {
                    DefaultTableModel model3 = (DefaultTableModel) tabela_HistoricoDose_resultados.getModel();
                    model3.setRowCount(0);
                    while (rs3.next()) {
                        model3.addRow(new Object[]{
                            rs3.getString("time_dos"),
                            rs3.getInt("dosimeter_id"),
                            rs3.getString("hp10_dos"),
                            rs3.getString("hp007_dos"),
                            rs3.getString("status_dos")
                        });
                    }
                }
            }

            // ----------------------------- HISTORICO BRANCO -----------------------------
            String sql4 = "SELECT * FROM historico_branco WHERE dosimeter_id = ? AND DATE(time_bg) = ?";
            try (PreparedStatement pst4 = con.prepareStatement(sql4)) {
                pst4.setInt(1, Integer.parseInt(idTexto));
                pst4.setString(2, dataFormatada);
                try (ResultSet rs4 = pst4.executeQuery()) {
                    DefaultTableModel model4 = (DefaultTableModel) tabela_HistoricoBranco_resultados.getModel();
                    model4.setRowCount(0);
                    while (rs4.next()) {
                        model4.addRow(new Object[]{
                            rs4.getString("time_bg"),
                            rs4.getInt("dosimeter_id"),
                            rs4.getString("hp10_bg"),
                            rs4.getString("hp007_bg"),
                            rs4.getString("status_bg")
                        });
                    }
                }
            }

            JOptionPane.showMessageDialog(null, "Busca concluída!", "System message", JOptionPane.INFORMATION_MESSAGE);

        } catch (ClassNotFoundException | SQLException e) {
            JOptionPane.showMessageDialog(null, "Erro na pesquisa: " + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        } finally {
            try {
                if (con != null) {
                    con.close();
                }
            } catch (SQLException e) {
                System.out.println("Erro ao fechar conexão: " + e.getMessage());
            }
        }
    }

    public void exportarDadosExcel(int numTabela) {
        // obs: removi gnujaxp.jar do JFreeChart do caminho de construção, funcionou o arquivo Excel!
        switch (numTabela) {
            case 1:    // tabela leitoras_osl
                try {
                    // salvar dados
                    fileChooser.setDialogTitle("Salve");
                    fileChooser.setSelectedFile(new File("Leitoras OSL")); // preenchido com nome do Arquivo!

                    int res = fileChooser.showSaveDialog(this);
                    if (res == JFileChooser.APPROVE_OPTION) {

                        File arq = fileChooser.getSelectedFile();
                        File saveFile = new File(arq.toString() + ".xlsx");
                        Workbook wb = new XSSFWorkbook();
                        Sheet sheet = wb.createSheet("customer");

                        Row rowCol = sheet.createRow(0);
                        for (int i = 0; i < tabela_RcfReader_resultados.getColumnCount(); i++) {
                            Cell cell = rowCol.createCell(i);
                            cell.setCellValue(tabela_RcfReader_resultados.getColumnName(i));
                            //System.out.println(tabela_RcfReader_resultados.getColumnName(i));
                        }

                        for (int j = 0; j < tabela_RcfReader_resultados.getRowCount(); j++) {
                            Row row = sheet.createRow(j + 1);
                            for (int k = 0; k < tabela_RcfReader_resultados.getColumnCount(); k++) {
                                Cell cell = row.createCell(k);
                                if (tabela_RcfReader_resultados.getValueAt(j, k) != null) {
                                    cell.setCellValue(tabela_RcfReader_resultados.getValueAt(j, k).toString());
                                    //System.out.println(tabela_RcfReader_resultados.getValueAt(j, k).toString());
                                }
                            }
                        }
                        FileOutputStream out = new FileOutputStream(new File(saveFile.toString()));
                        wb.write(out);
                        wb.close();
                        out.close();

                        try {
                            File path = new File(saveFile.toString());
                            Desktop.getDesktop().open(path);
                        } catch (IOException ioe) {
                            System.out.println(ioe);
                        }

                    } else {
                        JOptionPane.showMessageDialog(null, "Error generating file!");
                    }
                } catch (FileNotFoundException e) {
                    System.out.println(e);
                } catch (IOException io) {
                    System.out.println(io);
                }
                break;

            case 2:    // tabela ecc_dosimetros
                try {
                    // salvar dados
                    fileChooser.setDialogTitle("Salve");
                    fileChooser.setSelectedFile(new File("ECC Dosimetros")); // preenchido com nome do Arquivo!

                    int res = fileChooser.showSaveDialog(this);
                    if (res == JFileChooser.APPROVE_OPTION) {

                        File arq = fileChooser.getSelectedFile();
                        File saveFile = new File(arq.toString() + ".xlsx");
                        Workbook wb = new XSSFWorkbook();
                        Sheet sheet = wb.createSheet("customer");

                        Row rowCol = sheet.createRow(0);
                        for (int i = 0; i < tabela_EccDosimetros_resultados.getColumnCount(); i++) {
                            Cell cell = rowCol.createCell(i);
                            cell.setCellValue(tabela_EccDosimetros_resultados.getColumnName(i));
                            //System.out.println(tabela_EccDosimetros_resultados.getColumnName(i));
                        }

                        for (int j = 0; j < tabela_EccDosimetros_resultados.getRowCount(); j++) {
                            Row row = sheet.createRow(j + 1);
                            for (int k = 0; k < tabela_EccDosimetros_resultados.getColumnCount(); k++) {
                                Cell cell = row.createCell(k);
                                if (tabela_EccDosimetros_resultados.getValueAt(j, k) != null) {
                                    cell.setCellValue(tabela_EccDosimetros_resultados.getValueAt(j, k).toString());
                                    //System.out.println(tabela_EccDosimetros_resultados.getValueAt(j, k).toString());
                                }
                            }
                        }
                        FileOutputStream out = new FileOutputStream(new File(saveFile.toString()));
                        wb.write(out);
                        wb.close();
                        out.close();

                        try {
                            File path = new File(saveFile.toString());
                            Desktop.getDesktop().open(path);
                        } catch (IOException ioe) {
                            System.out.println(ioe);
                        }

                    } else {
                        JOptionPane.showMessageDialog(null, "Error generating file!");
                    }
                } catch (FileNotFoundException e) {
                    System.out.println(e);
                } catch (IOException io) {
                    System.out.println(io);
                }
                break;

            case 3:    // tabela historico_dose
                try {
                    // salvar dados
                    fileChooser.setDialogTitle("Salve");
                    fileChooser.setSelectedFile(new File("Historico Dose")); // preenchido com nome do Arquivo!

                    int res = fileChooser.showSaveDialog(this);
                    if (res == JFileChooser.APPROVE_OPTION) {

                        File arq = fileChooser.getSelectedFile();
                        File saveFile = new File(arq.toString() + ".xlsx");
                        Workbook wb = new XSSFWorkbook();
                        Sheet sheet = wb.createSheet("customer");

                        Row rowCol = sheet.createRow(0);
                        for (int i = 0; i < tabela_HistoricoDose_resultados.getColumnCount(); i++) {
                            Cell cell = rowCol.createCell(i);
                            cell.setCellValue(tabela_HistoricoDose_resultados.getColumnName(i));
                            //System.out.println(tabela_HistoricoDose_resultados.getColumnName(i));
                        }

                        for (int j = 0; j < tabela_HistoricoDose_resultados.getRowCount(); j++) {
                            Row row = sheet.createRow(j + 1);
                            for (int k = 0; k < tabela_HistoricoDose_resultados.getColumnCount(); k++) {
                                Cell cell = row.createCell(k);
                                if (tabela_HistoricoDose_resultados.getValueAt(j, k) != null) {
                                    cell.setCellValue(tabela_HistoricoDose_resultados.getValueAt(j, k).toString());
                                    //System.out.println(tabela_HistoricoDose_resultados.getValueAt(j, k).toString());
                                }
                            }
                        }
                        FileOutputStream out = new FileOutputStream(new File(saveFile.toString()));
                        wb.write(out);
                        wb.close();
                        out.close();

                        try {
                            File path = new File(saveFile.toString());
                            Desktop.getDesktop().open(path);
                        } catch (IOException ioe) {
                            System.out.println(ioe);
                        }

                    } else {
                        JOptionPane.showMessageDialog(null, "Error generating file!");
                    }
                } catch (FileNotFoundException e) {
                    System.out.println(e);
                } catch (IOException io) {
                    System.out.println(io);
                }
                break;

            case 4:    // tabela historico_branco
                try {
                    // salvar dados
                    fileChooser.setDialogTitle("Salve");
                    fileChooser.setSelectedFile(new File("Historico Branco")); // preenchido com nome do Arquivo!

                    int res = fileChooser.showSaveDialog(this);
                    if (res == JFileChooser.APPROVE_OPTION) {

                        File arq = fileChooser.getSelectedFile();
                        File saveFile = new File(arq.toString() + ".xlsx");
                        Workbook wb = new XSSFWorkbook();
                        Sheet sheet = wb.createSheet("customer");

                        Row rowCol = sheet.createRow(0);
                        for (int i = 0; i < tabela_HistoricoBranco_resultados.getColumnCount(); i++) {
                            Cell cell = rowCol.createCell(i);
                            cell.setCellValue(tabela_HistoricoBranco_resultados.getColumnName(i));
                            //System.out.println(tabela_HistoricoBranco_resultados.getColumnName(i));
                        }

                        for (int j = 0; j < tabela_HistoricoBranco_resultados.getRowCount(); j++) {
                            Row row = sheet.createRow(j + 1);
                            for (int k = 0; k < tabela_HistoricoBranco_resultados.getColumnCount(); k++) {
                                Cell cell = row.createCell(k);
                                if (tabela_HistoricoBranco_resultados.getValueAt(j, k) != null) {
                                    cell.setCellValue(tabela_HistoricoBranco_resultados.getValueAt(j, k).toString());
                                    //System.out.println(tabela_HistoricoBranco_resultados.getValueAt(j, k).toString());
                                }
                            }
                        }
                        FileOutputStream out = new FileOutputStream(new File(saveFile.toString()));
                        wb.write(out);
                        wb.close();
                        out.close();

                        try {
                            File path = new File(saveFile.toString());
                            Desktop.getDesktop().open(path);
                        } catch (IOException ioe) {
                            System.out.println(ioe);
                        }

                    } else {
                        JOptionPane.showMessageDialog(null, "Error generating file!");
                    }
                } catch (FileNotFoundException e) {
                    System.out.println(e);
                } catch (IOException io) {
                    System.out.println(io);
                }
                break;

            default:
                JOptionPane.showMessageDialog(null, "Select record type and write ID!\nThan click on the table to export data.",
                        "System message", JOptionPane.INFORMATION_MESSAGE);
                break;
        }
    }

    // Limpa a seleção de todas as tabelas exibidas na interface
    public void limparSelecaoTabelas() {
        tabela_RcfReader_resultados.clearSelection();         // Tabela das leitoras
        tabela_EccDosimetros_resultados.clearSelection();     // Tabela dos dosímetros
        tabela_HistoricoDose_resultados.clearSelection();     // Tabela do histórico de dose
        tabela_HistoricoBranco_resultados.clearSelection();   // Tabela do histórico branco
    }

    public void gerarRelatorioPDF() {
        try {
            Class.forName(DRIVER);
            con = (Connection) DriverManager.getConnection(URL, USER, PASS);

            // pesquisar toda a tabela
            String query2 = "SELECT * FROM Calibracao_Dosimetros "
                    + "ORDER BY Código ASC";

            pst = con.prepareStatement(query2);
            rs = pst.executeQuery();
            tabela_RcfReader_resultados.setModel(DbUtils.resultSetToTableModel(rs));

            pst = con.prepareStatement(query2);
            rs = pst.executeQuery();
            if (!rs.next()) {
                //eccHp10_buscar.setText("");
                JOptionPane.showMessageDialog(null, "Dosímetro não encontrado!",
                        "System message", JOptionPane.INFORMATION_MESSAGE);
            } else {
                //display results
                do {
                    String codigo = rs.getString("Código");
                    String ecc = rs.getString("ECC");
                    String data = rs.getString("Data");

                    id_pesquisar_buscar.setText(codigo);
                    //eccHp10_buscar.setText(ecc);
                    //dataInicio_buscar.setText(data);

                    arquivoDeTexto += data + " " + codigo + " " + ecc + "\r\n";

                } while (rs.next());
            }
            //System.out.println(arquivoDeTexto);

            String formato = "dd/MM/yyyy HH:mm:ss";
            String data = new SimpleDateFormat(formato).format(new java.util.Date());
            fileChooser.setDialogTitle("Export");
            int res = fileChooser.showSaveDialog(this);
            if (res == JFileChooser.APPROVE_OPTION) {
                File arq = fileChooser.getSelectedFile();
                try {
                    // chamar metodo para criar arquivo
                    escreverArquivo(arq.getPath());
                    arquivoDeTexto = "";

                    JOptionPane.showMessageDialog(null, new JLabel("Arquivo criado com sucesso!", JLabel.CENTER),
                            "System message", JOptionPane.PLAIN_MESSAGE);

                } catch (HeadlessException ioe) {
                    JOptionPane.showMessageDialog(null, new JLabel("Falha ao criar arquivo!", JLabel.CENTER),
                            "System message", JOptionPane.PLAIN_MESSAGE);
                }
            }

        } catch (SQLException se) {
            System.out.println("Falha na conexão BD: " + se);
        } catch (ClassNotFoundException ce) {
            System.out.println("Falha no Driver DB: " + ce);
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
                if (pst != null) {
                    pst.close();
                }
                if (con != null) {
                    con.close();
                }
            } catch (SQLException e) {
                System.out.println("Falha ao fechar DB: " + e);
            }
        }
    }

    public void escreverArquivo(String caminhoDoArquivo) {
        String formato = "dd/MM/yyyy HH:mm:ss";
        String dataHora = new SimpleDateFormat(formato).format(new java.util.Date());
        try {
            PrintWriter saida = new PrintWriter(new FileWriter(caminhoDoArquivo + ".csv"));//".txt"
            saida.print(dataHora + "\r\n" + arquivoDeTexto);
            arquivoDeTexto = "";
            saida.close();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, new JLabel("Failed to create file!", JLabel.CENTER),
                    "System message", JOptionPane.PLAIN_MESSAGE);
        }
    }

    public void apagarCamposPainel() {
        int painel = painel_Resultados.getSelectedIndex(); // 0 = Inserir, 1 = Atualizar, 2 = Selecionar, 3 = Deletar

        if (painel == 0) {  // painel Inserir
            // ECC dosimetros  
            idDosimetro_cadastrar.setText("");
            eccHp10_cadastrar.setText("");
            eccHp007_cadastrar.setText("");
            dataInicioDosimetro_cadastrar.setDate(null);
            dataFimDosimetro_cadastrar.setDate(null);

            // RCF leitoras
            idLeitora_cadastrar.setText("");
            rcfLeitora_cadastrar.setText("");
            dataInicioLeitora_cadastrar.setDate(null);
            dataFimLeitora_cadastrar.setDate(null);
            estadoLeitora_cadastrar.setSelectedIndex(0);

        } else if (painel == 1) { // painel Atualizar
            // ECC dosimetros  
            idDosimetro_atualizar.setText("");
            eccHp10_atualizar.setText("");
            eccHp007_atualizar.setText("");
            dataInicioDosimetro_atualizar.setDate(null);
            dataFimDosimetro_atualizar.setDate(null);

            // RCF leitoras
            idLeitora_atualizar.setText("");
            rcfLeitora_atualizar.setText("");
            dataInicioLeitora_atualizar.setDate(null);
            dataFimLeitora_atualizar.setDate(null);
            estadoLeitora_atualizar.setSelectedIndex(0);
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

        jSeparator1 = new javax.swing.JSeparator();
        jPanel5 = new javax.swing.JPanel();
        painel_Resultados = new javax.swing.JTabbedPane();
        jPanel6 = new javax.swing.JPanel();
        jLabel12 = new javax.swing.JLabel();
        idDosimetro_cadastrar = new javax.swing.JTextField();
        eccHp10_cadastrar = new javax.swing.JTextField();
        jLabel17 = new javax.swing.JLabel();
        jLabel39 = new javax.swing.JLabel();
        eccHp007_cadastrar = new javax.swing.JTextField();
        jSeparator10 = new javax.swing.JSeparator();
        jLabel50 = new javax.swing.JLabel();
        jLabel51 = new javax.swing.JLabel();
        jLabel54 = new javax.swing.JLabel();
        rcfLeitora_cadastrar = new javax.swing.JTextField();
        botao_novo_cadastrar = new javax.swing.JButton();
        botao_cancelar_cadastrar = new javax.swing.JButton();
        jLabel52 = new javax.swing.JLabel();
        idLeitora_cadastrar = new javax.swing.JTextField();
        jLabel53 = new javax.swing.JLabel();
        estadoLeitora_cadastrar = new javax.swing.JComboBox<>();
        jLabel59 = new javax.swing.JLabel();
        jLabel60 = new javax.swing.JLabel();
        jLabel55 = new javax.swing.JLabel();
        tipoRegistro_cadastrar = new javax.swing.JComboBox<>();
        dataInicioDosimetro_cadastrar = new com.toedter.calendar.JDateChooser();
        dataFimDosimetro_cadastrar = new com.toedter.calendar.JDateChooser();
        dataInicioLeitora_cadastrar = new com.toedter.calendar.JDateChooser();
        dataFimLeitora_cadastrar = new com.toedter.calendar.JDateChooser();
        jPanel7 = new javax.swing.JPanel();
        jLabel15 = new javax.swing.JLabel();
        idDosimetro_atualizar = new javax.swing.JTextField();
        jLabel56 = new javax.swing.JLabel();
        jLabel57 = new javax.swing.JLabel();
        idLeitora_atualizar = new javax.swing.JTextField();
        jLabel68 = new javax.swing.JLabel();
        jLabel19 = new javax.swing.JLabel();
        eccHp10_atualizar = new javax.swing.JTextField();
        jLabel58 = new javax.swing.JLabel();
        jLabel69 = new javax.swing.JLabel();
        rcfLeitora_atualizar = new javax.swing.JTextField();
        jLabel70 = new javax.swing.JLabel();
        jLabel71 = new javax.swing.JLabel();
        jSeparator11 = new javax.swing.JSeparator();
        estadoLeitora_atualizar = new javax.swing.JComboBox<>();
        jLabel72 = new javax.swing.JLabel();
        eccHp007_atualizar = new javax.swing.JTextField();
        jLabel46 = new javax.swing.JLabel();
        tipoRegistro_atualizar = new javax.swing.JComboBox<>();
        botao_mudar_atualizar = new javax.swing.JButton();
        botao_cancelar_atualizar = new javax.swing.JButton();
        dataInicioDosimetro_atualizar = new com.toedter.calendar.JDateChooser();
        dataFimDosimetro_atualizar = new com.toedter.calendar.JDateChooser();
        dataInicioLeitora_atualizar = new com.toedter.calendar.JDateChooser();
        dataFimLeitora_atualizar = new com.toedter.calendar.JDateChooser();
        jPanel8 = new javax.swing.JPanel();
        jLabel9 = new javax.swing.JLabel();
        id_pesquisar_buscar = new javax.swing.JTextField();
        jLabel73 = new javax.swing.JLabel();
        tipoRegistro_buscar = new javax.swing.JComboBox<>();
        botao_cancelar_buscar = new javax.swing.JButton();
        botao_pesquisarDados_buscar = new javax.swing.JButton();
        jSeparator12 = new javax.swing.JSeparator();
        jLabel74 = new javax.swing.JLabel();
        filtroData_buscar = new com.toedter.calendar.JDateChooser();
        botao_exportarDados_buscar = new javax.swing.JButton();
        opcao_filtroData_buscar = new javax.swing.JCheckBox();
        jPanel9 = new javax.swing.JPanel();
        jLabel11 = new javax.swing.JLabel();
        id_pesquisar_deletar = new javax.swing.JTextField();
        jLabel77 = new javax.swing.JLabel();
        tipoRegistro_deletar = new javax.swing.JComboBox<>();
        jLabel78 = new javax.swing.JLabel();
        filtroData_deletar = new com.toedter.calendar.JDateChooser();
        jSeparator14 = new javax.swing.JSeparator();
        botao_excluirDados_deletar = new javax.swing.JButton();
        botao_cancelar_deletar = new javax.swing.JButton();
        opcao_filtroData_deletar = new javax.swing.JCheckBox();
        jScrollPane3 = new javax.swing.JScrollPane();
        tabela_RcfReader_resultados = new javax.swing.JTable();
        jScrollPane4 = new javax.swing.JScrollPane();
        tabela_HistoricoBranco_resultados = new javax.swing.JTable();
        jScrollPane5 = new javax.swing.JScrollPane();
        tabela_EccDosimetros_resultados = new javax.swing.JTable();
        jScrollPane6 = new javax.swing.JScrollPane();
        tabela_HistoricoDose_resultados = new javax.swing.JTable();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Dose History");
        setResizable(false);

        jPanel5.setBorder(javax.swing.BorderFactory.createEtchedBorder());

        painel_Resultados.setBorder(null);

        jLabel12.setText("Dosimeter ID:");

        jLabel17.setText("ECC Hp10:");

        jLabel39.setText("ECC Hp007:");

        jLabel50.setText("End of Date:");

        jLabel51.setText("Begin of Date:");

        jLabel54.setText("RCF:");

        rcfLeitora_cadastrar.setEnabled(false);

        botao_novo_cadastrar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_novo_cadastrar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/upload_24x24.png"))); // NOI18N
        botao_novo_cadastrar.setText("OK");
        botao_novo_cadastrar.setToolTipText("New Record");
        botao_novo_cadastrar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_novo_cadastrar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_novo_cadastrar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_novo_cadastrarActionPerformed(evt);
            }
        });

        botao_cancelar_cadastrar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_cancelar_cadastrar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/excluir_24x24.png"))); // NOI18N
        botao_cancelar_cadastrar.setText("Cancel");
        botao_cancelar_cadastrar.setToolTipText("Cancel Record");
        botao_cancelar_cadastrar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_cancelar_cadastrar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_cancelar_cadastrar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_cancelar_cadastrarActionPerformed(evt);
            }
        });

        jLabel52.setText("Reader ID:");

        idLeitora_cadastrar.setEnabled(false);

        jLabel53.setText("Active:");

        estadoLeitora_cadastrar.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "       ", "Yes", "No" }));
        estadoLeitora_cadastrar.setEnabled(false);

        jLabel59.setText("Begin of Date:");

        jLabel60.setText("End of Date:");

        jLabel55.setText("*Register Type:");

        tipoRegistro_cadastrar.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Dosimeter", "Reader" }));
        tipoRegistro_cadastrar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tipoRegistro_cadastrarActionPerformed(evt);
            }
        });

        dataInicioDosimetro_cadastrar.setDateFormatString("dd-MM-yyyy");

        dataFimDosimetro_cadastrar.setDateFormatString("dd-MM-yyyy");

        dataInicioLeitora_cadastrar.setDateFormatString("dd-MM-yyyy");
        dataInicioLeitora_cadastrar.setEnabled(false);

        dataFimLeitora_cadastrar.setDateFormatString("dd-MM-yyyy");
        dataFimLeitora_cadastrar.setEnabled(false);

        javax.swing.GroupLayout jPanel6Layout = new javax.swing.GroupLayout(jPanel6);
        jPanel6.setLayout(jPanel6Layout);
        jPanel6Layout.setHorizontalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel6Layout.createSequentialGroup()
                        .addComponent(jLabel55, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(tipoRegistro_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(451, 451, 451)
                        .addComponent(botao_novo_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(botao_cancelar_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, 104, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(42, 42, 42))
                    .addComponent(jSeparator10, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel6Layout.createSequentialGroup()
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel12)
                            .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel39, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                            .addComponent(eccHp10_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(eccHp007_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(idDosimetro_cadastrar, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(21, 21, 21)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel50, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel51, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(dataInicioDosimetro_cadastrar, javax.swing.GroupLayout.DEFAULT_SIZE, 125, Short.MAX_VALUE)
                            .addComponent(dataFimDosimetro_cadastrar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(21, 21, 21)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel54, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel53, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel52))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(idLeitora_cadastrar)
                            .addComponent(rcfLeitora_cadastrar)
                            .addComponent(estadoLeitora_cadastrar, 0, 125, Short.MAX_VALUE))
                        .addGap(21, 21, 21)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel59, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel60, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(dataInicioLeitora_cadastrar, javax.swing.GroupLayout.DEFAULT_SIZE, 125, Short.MAX_VALUE)
                            .addComponent(dataFimLeitora_cadastrar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addContainerGap())))
        );
        jPanel6Layout.setVerticalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel12)
                    .addComponent(idDosimetro_cadastrar)
                    .addComponent(jLabel51)
                    .addComponent(dataInicioDosimetro_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel52)
                    .addComponent(idLeitora_cadastrar)
                    .addComponent(jLabel59)
                    .addComponent(dataInicioLeitora_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel17)
                    .addComponent(eccHp10_cadastrar)
                    .addComponent(jLabel50)
                    .addComponent(dataFimDosimetro_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel54)
                    .addComponent(rcfLeitora_cadastrar)
                    .addComponent(jLabel60)
                    .addComponent(dataFimLeitora_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel39)
                    .addComponent(eccHp007_cadastrar)
                    .addComponent(jLabel53)
                    .addComponent(estadoLeitora_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addComponent(jSeparator10, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel55)
                    .addComponent(tipoRegistro_cadastrar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(botao_novo_cadastrar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(botao_cancelar_cadastrar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        painel_Resultados.addTab("Register", jPanel6);

        jLabel15.setText("Dosimeter ID:");

        idDosimetro_atualizar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                idDosimetro_atualizarActionPerformed(evt);
            }
        });

        jLabel56.setText("Begin of Date:");

        jLabel57.setText("Reader ID:");

        idLeitora_atualizar.setEnabled(false);
        idLeitora_atualizar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                idLeitora_atualizarActionPerformed(evt);
            }
        });

        jLabel68.setText("Begin of Date:");

        jLabel19.setText("ECC Hp10:");

        jLabel58.setText("End of Date:");

        jLabel69.setText("RCF:");

        rcfLeitora_atualizar.setEnabled(false);

        jLabel70.setText("End of Date:");

        jLabel71.setText("*Register Type:");

        estadoLeitora_atualizar.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "       ", "Yes", "No" }));
        estadoLeitora_atualizar.setEnabled(false);

        jLabel72.setText("Active:");

        jLabel46.setText("ECC Hp007:");

        tipoRegistro_atualizar.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Dosimeter", "Reader" }));
        tipoRegistro_atualizar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tipoRegistro_atualizarActionPerformed(evt);
            }
        });

        botao_mudar_atualizar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_mudar_atualizar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/atualizar_24x24.png"))); // NOI18N
        botao_mudar_atualizar.setText("OK");
        botao_mudar_atualizar.setToolTipText("Update Record");
        botao_mudar_atualizar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_mudar_atualizar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_mudar_atualizar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_mudar_atualizarActionPerformed(evt);
            }
        });

        botao_cancelar_atualizar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_cancelar_atualizar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/excluir_24x24.png"))); // NOI18N
        botao_cancelar_atualizar.setText("Cancel");
        botao_cancelar_atualizar.setToolTipText("Cancel Update");
        botao_cancelar_atualizar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_cancelar_atualizar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_cancelar_atualizar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_cancelar_atualizarActionPerformed(evt);
            }
        });

        dataInicioDosimetro_atualizar.setDateFormatString("dd-MM-yyyy");

        dataFimDosimetro_atualizar.setDateFormatString("dd-MM-yyyy");

        dataInicioLeitora_atualizar.setDateFormatString("dd-MM-yyyy");
        dataInicioLeitora_atualizar.setEnabled(false);

        dataFimLeitora_atualizar.setDateFormatString("dd-MM-yyyy");
        dataFimLeitora_atualizar.setEnabled(false);

        javax.swing.GroupLayout jPanel7Layout = new javax.swing.GroupLayout(jPanel7);
        jPanel7.setLayout(jPanel7Layout);
        jPanel7Layout.setHorizontalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel7Layout.createSequentialGroup()
                        .addComponent(jLabel71, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(tipoRegistro_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(451, 451, 451)
                        .addComponent(botao_mudar_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(botao_cancelar_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, 104, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(42, 42, 42))
                    .addComponent(jSeparator11, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel7Layout.createSequentialGroup()
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel15)
                            .addComponent(jLabel19, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel46, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                            .addComponent(eccHp10_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(eccHp007_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(idDosimetro_atualizar, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(21, 21, 21)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel58, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel56, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(dataInicioDosimetro_atualizar, javax.swing.GroupLayout.DEFAULT_SIZE, 125, Short.MAX_VALUE)
                            .addComponent(dataFimDosimetro_atualizar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(21, 21, 21)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel69, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel72, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel57))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(idLeitora_atualizar)
                            .addComponent(rcfLeitora_atualizar)
                            .addComponent(estadoLeitora_atualizar, 0, 125, Short.MAX_VALUE))
                        .addGap(21, 21, 21)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel68, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel70, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(dataInicioLeitora_atualizar, javax.swing.GroupLayout.DEFAULT_SIZE, 125, Short.MAX_VALUE)
                            .addComponent(dataFimLeitora_atualizar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addContainerGap())))
        );
        jPanel7Layout.setVerticalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel15)
                    .addComponent(idDosimetro_atualizar)
                    .addComponent(jLabel56)
                    .addComponent(dataInicioDosimetro_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(idLeitora_atualizar)
                    .addComponent(jLabel57)
                    .addComponent(jLabel68)
                    .addComponent(dataInicioLeitora_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel19)
                    .addComponent(eccHp10_atualizar)
                    .addComponent(jLabel58)
                    .addComponent(dataFimDosimetro_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel69)
                    .addComponent(rcfLeitora_atualizar)
                    .addComponent(jLabel70)
                    .addComponent(dataFimLeitora_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel46)
                    .addComponent(eccHp007_atualizar)
                    .addComponent(jLabel72)
                    .addComponent(estadoLeitora_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addComponent(jSeparator11, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel71)
                    .addComponent(tipoRegistro_atualizar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(botao_mudar_atualizar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(botao_cancelar_atualizar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        painel_Resultados.addTab("Update", jPanel7);

        jLabel9.setText("Dosimeter ID:");

        id_pesquisar_buscar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                id_pesquisar_buscarActionPerformed(evt);
            }
        });

        jLabel73.setText("*Register Type:");

        tipoRegistro_buscar.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Dosimeter", "Reader" }));
        tipoRegistro_buscar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tipoRegistro_buscarActionPerformed(evt);
            }
        });

        botao_cancelar_buscar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_cancelar_buscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/excluir_24x24.png"))); // NOI18N
        botao_cancelar_buscar.setText("Cancel");
        botao_cancelar_buscar.setToolTipText("Cancel Select");
        botao_cancelar_buscar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_cancelar_buscar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_cancelar_buscar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_cancelar_buscarActionPerformed(evt);
            }
        });

        botao_pesquisarDados_buscar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_pesquisarDados_buscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/pesquisar_24x24.png"))); // NOI18N
        botao_pesquisarDados_buscar.setText("OK");
        botao_pesquisarDados_buscar.setToolTipText("Select All Data");
        botao_pesquisarDados_buscar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_pesquisarDados_buscar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_pesquisarDados_buscar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_pesquisarDados_buscarActionPerformed(evt);
            }
        });

        jLabel74.setText("Daily Reading:");

        filtroData_buscar.setDateFormatString("dd-MM-yyyy");

        botao_exportarDados_buscar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_exportarDados_buscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/excel_24x24.png"))); // NOI18N
        botao_exportarDados_buscar.setText("Export");
        botao_exportarDados_buscar.setToolTipText("Export Data");
        botao_exportarDados_buscar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_exportarDados_buscar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_exportarDados_buscar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_exportarDados_buscarActionPerformed(evt);
            }
        });

        opcao_filtroData_buscar.setText("Date Filter");
        opcao_filtroData_buscar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                opcao_filtroData_buscarActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel8Layout = new javax.swing.GroupLayout(jPanel8);
        jPanel8.setLayout(jPanel8Layout);
        jPanel8Layout.setHorizontalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator12)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel8Layout.createSequentialGroup()
                        .addComponent(botao_exportarDados_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 564, Short.MAX_VALUE)
                        .addComponent(botao_pesquisarDados_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(botao_cancelar_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, 104, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(43, 43, 43))
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(opcao_filtroData_buscar)
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addComponent(id_pesquisar_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, 316, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(74, 74, 74)
                                .addComponent(jLabel73)
                                .addGap(18, 18, 18)
                                .addComponent(tipoRegistro_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(jLabel74)
                                .addGap(18, 18, 18)
                                .addComponent(filtroData_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, 169, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(jLabel9))
                        .addContainerGap())))
        );
        jPanel8Layout.setVerticalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addComponent(jLabel9)
                .addGap(18, 18, 18)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel73)
                    .addComponent(id_pesquisar_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tipoRegistro_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel74)
                    .addComponent(filtroData_buscar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(31, 31, 31)
                .addComponent(opcao_filtroData_buscar)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator12, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(botao_exportarDados_buscar)
                    .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(botao_pesquisarDados_buscar)
                        .addComponent(botao_cancelar_buscar)))
                .addGap(9, 9, 9))
        );

        painel_Resultados.addTab("Search", jPanel8);

        jLabel11.setText("Dosimeter ID:");

        id_pesquisar_deletar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                id_pesquisar_deletarActionPerformed(evt);
            }
        });

        jLabel77.setText("*Register Type:");

        tipoRegistro_deletar.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Dosimeter", "Reader" }));

        jLabel78.setText("Daily Reading:");

        filtroData_deletar.setDateFormatString("dd-MM-yyyy");

        botao_excluirDados_deletar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_excluirDados_deletar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/lixeira_24x24.png"))); // NOI18N
        botao_excluirDados_deletar.setText("OK");
        botao_excluirDados_deletar.setToolTipText("Delete Data");
        botao_excluirDados_deletar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_excluirDados_deletar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_excluirDados_deletar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_excluirDados_deletarActionPerformed(evt);
            }
        });

        botao_cancelar_deletar.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        botao_cancelar_deletar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/excluir_24x24.png"))); // NOI18N
        botao_cancelar_deletar.setText("Cancel");
        botao_cancelar_deletar.setToolTipText("Cancel Delete");
        botao_cancelar_deletar.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        botao_cancelar_deletar.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        botao_cancelar_deletar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                botao_cancelar_deletarActionPerformed(evt);
            }
        });

        opcao_filtroData_deletar.setText("Date Filter");

        javax.swing.GroupLayout jPanel9Layout = new javax.swing.GroupLayout(jPanel9);
        jPanel9.setLayout(jPanel9Layout);
        jPanel9Layout.setHorizontalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel9Layout.createSequentialGroup()
                .addGap(0, 0, Short.MAX_VALUE)
                .addComponent(botao_excluirDados_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(botao_cancelar_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, 104, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(43, 43, 43))
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator14)
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(opcao_filtroData_deletar)
                            .addComponent(jLabel11)
                            .addGroup(jPanel9Layout.createSequentialGroup()
                                .addComponent(id_pesquisar_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, 316, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(74, 74, 74)
                                .addComponent(jLabel77)
                                .addGap(18, 18, 18)
                                .addComponent(tipoRegistro_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(jLabel78)
                                .addGap(18, 18, 18)
                                .addComponent(filtroData_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, 169, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addContainerGap(29, Short.MAX_VALUE))))
        );
        jPanel9Layout.setVerticalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addComponent(jLabel11)
                .addGap(18, 18, 18)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel77)
                    .addComponent(id_pesquisar_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tipoRegistro_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel78)
                    .addComponent(filtroData_deletar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(31, 31, 31)
                .addComponent(opcao_filtroData_deletar)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator14, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(botao_excluirDados_deletar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(botao_cancelar_deletar)))
        );

        painel_Resultados.addTab("Delete", jPanel9);

        tabela_RcfReader_resultados.setAutoCreateRowSorter(true);
        tabela_RcfReader_resultados.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 204), 2));
        tabela_RcfReader_resultados.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tabela_RcfReader_resultados.setModel(new javax.swing.table.DefaultTableModel(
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
                {null, null, null, null, null}
            },
            new String [] {
                "Reader", "RCF", "Active", "Begin Date", "End Date"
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
        tabela_RcfReader_resultados.setToolTipText("RCF Reader");
        tabela_RcfReader_resultados.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tabela_RcfReader_resultadosMouseClicked(evt);
            }
        });
        jScrollPane3.setViewportView(tabela_RcfReader_resultados);

        tabela_HistoricoBranco_resultados.setAutoCreateRowSorter(true);
        tabela_HistoricoBranco_resultados.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 204), 2));
        tabela_HistoricoBranco_resultados.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tabela_HistoricoBranco_resultados.setModel(new javax.swing.table.DefaultTableModel(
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
        tabela_HistoricoBranco_resultados.setToolTipText("Background");
        tabela_HistoricoBranco_resultados.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tabela_HistoricoBranco_resultadosMouseClicked(evt);
            }
        });
        jScrollPane4.setViewportView(tabela_HistoricoBranco_resultados);

        tabela_EccDosimetros_resultados.setAutoCreateRowSorter(true);
        tabela_EccDosimetros_resultados.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 204), 2));
        tabela_EccDosimetros_resultados.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tabela_EccDosimetros_resultados.setModel(new javax.swing.table.DefaultTableModel(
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
                {null, null, null, null, null}
            },
            new String [] {
                "Dosimeter", "ECC Hp(10)", "ECC Hp(0.07)", "Begin Date", "End Date"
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
        tabela_EccDosimetros_resultados.setToolTipText("ECC Dosimeter");
        tabela_EccDosimetros_resultados.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tabela_EccDosimetros_resultadosMouseClicked(evt);
            }
        });
        jScrollPane5.setViewportView(tabela_EccDosimetros_resultados);

        tabela_HistoricoDose_resultados.setAutoCreateRowSorter(true);
        tabela_HistoricoDose_resultados.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 204), 2));
        tabela_HistoricoDose_resultados.setFont(new java.awt.Font("Arial", 0, 12)); // NOI18N
        tabela_HistoricoDose_resultados.setModel(new javax.swing.table.DefaultTableModel(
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
        tabela_HistoricoDose_resultados.setToolTipText("Personal Dose");
        tabela_HistoricoDose_resultados.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tabela_HistoricoDose_resultadosMouseClicked(evt);
            }
        });
        jScrollPane6.setViewportView(tabela_HistoricoDose_resultados);

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addGap(18, 18, 18)
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                            .addComponent(jScrollPane6, javax.swing.GroupLayout.PREFERRED_SIZE, 461, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jScrollPane4, javax.swing.GroupLayout.PREFERRED_SIZE, 461, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                            .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 451, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(painel_Resultados, javax.swing.GroupLayout.PREFERRED_SIZE, 949, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(14, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(painel_Resultados, javax.swing.GroupLayout.PREFERRED_SIZE, 231, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jScrollPane6, javax.swing.GroupLayout.DEFAULT_SIZE, 166, Short.MAX_VALUE)
                    .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 167, Short.MAX_VALUE)
                    .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
                .addContainerGap(26, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(20, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );

        setSize(new java.awt.Dimension(1015, 675));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void botao_novo_cadastrarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_novo_cadastrarActionPerformed
        cadastrarDados();
    }//GEN-LAST:event_botao_novo_cadastrarActionPerformed

    private void botao_cancelar_cadastrarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_cancelar_cadastrarActionPerformed
        apagarCamposPainel();
    }//GEN-LAST:event_botao_cancelar_cadastrarActionPerformed

    private void tipoRegistro_cadastrarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tipoRegistro_cadastrarActionPerformed
        // cadastrar novo dosimetro
        if (tipoRegistro_cadastrar.getSelectedIndex() == 0) {
            // dados leitoras
            idLeitora_cadastrar.setEnabled(false);
            rcfLeitora_cadastrar.setEnabled(false);
            dataInicioLeitora_cadastrar.setEnabled(false);
            dataFimLeitora_cadastrar.setEnabled(false);
            estadoLeitora_cadastrar.setEnabled(false);

            // dados dosimetros 
            idDosimetro_cadastrar.setEnabled(true);
            eccHp10_cadastrar.setEnabled(true);
            eccHp007_cadastrar.setEnabled(true);
            dataInicioDosimetro_cadastrar.setEnabled(true);
            dataFimDosimetro_cadastrar.setEnabled(true);
        }

        // cadastrar nova leitora
        if (tipoRegistro_cadastrar.getSelectedIndex() == 1) {
            // dados leitoras
            idLeitora_cadastrar.setEnabled(true);
            rcfLeitora_cadastrar.setEnabled(true);
            dataInicioLeitora_cadastrar.setEnabled(true);
            dataFimLeitora_cadastrar.setEnabled(true);
            estadoLeitora_cadastrar.setEnabled(true);

            // dados dosimetros 
            idDosimetro_cadastrar.setEnabled(false);
            eccHp10_cadastrar.setEnabled(false);
            eccHp007_cadastrar.setEnabled(false);
            dataInicioDosimetro_cadastrar.setEnabled(false);
            dataFimDosimetro_cadastrar.setEnabled(false);
        }
        apagarCamposPainel();
    }//GEN-LAST:event_tipoRegistro_cadastrarActionPerformed

    private void tipoRegistro_atualizarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tipoRegistro_atualizarActionPerformed
        // atualizar novo dosimetro
        if (tipoRegistro_atualizar.getSelectedIndex() == 0) {
            // dados leitoras
            idLeitora_atualizar.setEnabled(false);
            rcfLeitora_atualizar.setEnabled(false);
            dataInicioLeitora_atualizar.setEnabled(false);
            dataFimLeitora_atualizar.setEnabled(false);
            estadoLeitora_atualizar.setEnabled(false);

            // dados dosimetros 
            idDosimetro_atualizar.setEnabled(true);
            eccHp10_atualizar.setEnabled(true);
            eccHp007_atualizar.setEnabled(true);
            dataInicioDosimetro_atualizar.setEnabled(true);
            dataFimDosimetro_atualizar.setEnabled(true);

        }

        // atualizar nova leitora
        if (tipoRegistro_atualizar.getSelectedIndex() == 1) {
            // dados leitoras
            idLeitora_atualizar.setEnabled(true);
            rcfLeitora_atualizar.setEnabled(true);
            dataInicioLeitora_atualizar.setEnabled(true);
            dataFimLeitora_atualizar.setEnabled(true);
            estadoLeitora_atualizar.setEnabled(true);

            // dados dosimetros 
            idDosimetro_atualizar.setEnabled(false);
            eccHp10_atualizar.setEnabled(false);
            eccHp007_atualizar.setEnabled(false);
            dataInicioDosimetro_atualizar.setEnabled(false);
            dataFimDosimetro_atualizar.setEnabled(false);

        }
        apagarCamposPainel();
    }//GEN-LAST:event_tipoRegistro_atualizarActionPerformed

    private void botao_mudar_atualizarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_mudar_atualizarActionPerformed
        atualizarDados();
    }//GEN-LAST:event_botao_mudar_atualizarActionPerformed

    private void botao_cancelar_atualizarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_cancelar_atualizarActionPerformed
        // atualizar dosimetro
        if (tipoRegistro_atualizar.getSelectedIndex() == 0) {
            // dados leitoras
            idLeitora_atualizar.setEnabled(false);
            rcfLeitora_atualizar.setEnabled(false);
            dataInicioLeitora_atualizar.setEnabled(false);
            dataFimLeitora_atualizar.setEnabled(false);
            estadoLeitora_atualizar.setEnabled(false);

            // dados dosimetros 
            idDosimetro_atualizar.setEnabled(true);
            eccHp10_atualizar.setEnabled(true);
            eccHp007_atualizar.setEnabled(true);
            dataInicioDosimetro_atualizar.setEnabled(true);
            dataFimDosimetro_atualizar.setEnabled(true);

        }

        // atualizar leitora
        if (tipoRegistro_atualizar.getSelectedIndex() == 1) {
            // dados leitoras
            idLeitora_atualizar.setEnabled(true);
            rcfLeitora_atualizar.setEnabled(true);
            dataInicioLeitora_atualizar.setEnabled(true);
            dataFimLeitora_atualizar.setEnabled(true);
            estadoLeitora_atualizar.setEnabled(true);

            // dados dosimetros 
            idDosimetro_atualizar.setEnabled(false);
            eccHp10_atualizar.setEnabled(false);
            eccHp007_atualizar.setEnabled(false);
            dataInicioDosimetro_atualizar.setEnabled(false);
            dataFimDosimetro_atualizar.setEnabled(false);

        }

        apagarCamposPainel();
    }//GEN-LAST:event_botao_cancelar_atualizarActionPerformed

    private void botao_cancelar_buscarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_cancelar_buscarActionPerformed
        apagarCamposTabelas();
        filtroData_buscar.setDate(null);
        opcao_filtroData_buscar.setSelected(false);
        id_pesquisar_buscar.setText("");
    }//GEN-LAST:event_botao_cancelar_buscarActionPerformed

    private void botao_pesquisarDados_buscarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_pesquisarDados_buscarActionPerformed
        //if (opcao_filtroData_buscar.isSelected()) {
        //    pesquisarDadosFiltro(); // exibe dados com filtro data
        //} else {
        exibirTabelas();        // exibe dados sem filtro data
        //}
    }//GEN-LAST:event_botao_pesquisarDados_buscarActionPerformed

    private void botao_excluirDados_deletarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_excluirDados_deletarActionPerformed
        deletarDados(flagTabelas);
        flagTabelas = 0;
        exibirTabelas();
        limparSelecaoTabelas();
    }//GEN-LAST:event_botao_excluirDados_deletarActionPerformed

    private void botao_cancelar_deletarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_cancelar_deletarActionPerformed
        apagarCamposTabelas();
        filtroData_deletar.setDate(null);
        opcao_filtroData_deletar.setSelected(false);
        id_pesquisar_deletar.setText("");
    }//GEN-LAST:event_botao_cancelar_deletarActionPerformed

    private void tabela_RcfReader_resultadosMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tabela_RcfReader_resultadosMouseClicked
        flagTabelas = 1; // tabela leitoras_osl
    }//GEN-LAST:event_tabela_RcfReader_resultadosMouseClicked

    private void botao_exportarDados_buscarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_botao_exportarDados_buscarActionPerformed
        exportarDadosExcel(flagTabelas);
        flagTabelas = 0;
        //exibirTabelas();
        limparSelecaoTabelas();
    }//GEN-LAST:event_botao_exportarDados_buscarActionPerformed

    private void tabela_HistoricoBranco_resultadosMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tabela_HistoricoBranco_resultadosMouseClicked
        flagTabelas = 4; // tabela historico_branco
    }//GEN-LAST:event_tabela_HistoricoBranco_resultadosMouseClicked

    private void tabela_EccDosimetros_resultadosMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tabela_EccDosimetros_resultadosMouseClicked
        flagTabelas = 2; // tabela ecc_dosimetros
    }//GEN-LAST:event_tabela_EccDosimetros_resultadosMouseClicked

    private void tabela_HistoricoDose_resultadosMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tabela_HistoricoDose_resultadosMouseClicked
        flagTabelas = 3; // tabela historico_dose
    }//GEN-LAST:event_tabela_HistoricoDose_resultadosMouseClicked

    private void idDosimetro_atualizarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_idDosimetro_atualizarActionPerformed
        if (idDosimetro_atualizar.getText().equals("")) {
            JOptionPane.showMessageDialog(null, "Write dosimeter id!",
                    "System message", JOptionPane.INFORMATION_MESSAGE);
        } else {
            // pesquisar dosimetro no BD
            try {
                String dataInicioDosimetroAUX = "";
                String dataFimDosimetroAUX = "";

                idDosimetro_atualizar.requestFocus();
                idDosimetro_atualizar.setCaretPosition(0);
                String IDAtual = idDosimetro_atualizar.getText().substring(0, 10);

                String newID = "";
                if (idDosimetro_atualizar.getText().length() > 12) {
                    newID = idDosimetro_atualizar.getText().substring(10, 20);
                }
                if (!newID.equals("")) {
                    IDAtual = newID;
                }
                idDosimetro_atualizar.setText(IDAtual);
                idDosimetro_atualizar.setCaretPosition(0);

                Class.forName(DRIVER);
                con = (Connection) DriverManager.getConnection(URL, USER, PASS);

                // pesquisar com filtro id dosimetro
                String query2 = "SELECT * FROM ecc_dosimetros WHERE dosimeter_id LIKE ?";
                pst = con.prepareStatement(query2);

                pst.setString(1, idDosimetro_atualizar.getText() + "%");
                rs = pst.executeQuery();

                if (!rs.next()) {
                    JOptionPane.showMessageDialog(null, "Dosimeter not found!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                    apagarCamposTabelas();
                } else {
                    idDosimetro_atualizar.setText(rs.getString("dosimeter_id"));

                    // Formatador para 3 casas decimais com ponto como separador
                    DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
                    DecimalFormat df = new DecimalFormat("0.000", symbols);

                    // Leitura e formatação dos valores numéricos
                    if (rs.getString("ecc_Hp10") != null) {
                        eccHp10_atualizar.setText(df.format(rs.getDouble("ecc_Hp10")));
                    } else {
                        eccHp10_atualizar.setText("");
                    }

                    if (rs.getString("ecc_Hp007") != null) {
                        eccHp007_atualizar.setText(df.format(rs.getDouble("ecc_Hp007")));
                    } else {
                        eccHp007_atualizar.setText("");
                    }

                    //-----------------
                    dataInicioDosimetroAUX = rs.getString("begin_date");
                    Date dataInicioAUX = new SimpleDateFormat("yyyy-MM-dd").parse(dataInicioDosimetroAUX);
                    dataInicioDosimetro_atualizar.setDate(dataInicioAUX);

                    if (rs.getString("end_date") == null) {
                        dataFimDosimetro_atualizar.setDate(null);
                    } else {
                        dataFimDosimetroAUX = rs.getString("end_date");
                        Date dataFimAUX = new SimpleDateFormat("yyyy-MM-dd").parse(dataFimDosimetroAUX);
                        dataFimDosimetro_atualizar.setDate(dataFimAUX);
                    }
                    //-----------------
                }
            } catch (SQLException se) {
                System.out.println("DB connection failed: " + se);
            } catch (ClassNotFoundException ce) {
                System.out.println("DB Driver Failure: " + ce);
            } catch (ParseException ex) {
                Logger.getLogger(TelaResultados.class.getName()).log(Level.SEVERE, null, ex);
            } finally {
                try {
                    if (rs != null) {
                        rs.close();
                    }
                    if (pst != null) {
                        pst.close();
                    }
                    if (con != null) {
                        con.close();
                    }
                } catch (SQLException e) {
                    System.out.println("Failed to close DB: " + e);
                }
            }
        }
    }//GEN-LAST:event_idDosimetro_atualizarActionPerformed

    private void idLeitora_atualizarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_idLeitora_atualizarActionPerformed
        if (idLeitora_atualizar.getText().equals("")) {
            JOptionPane.showMessageDialog(null, "Write reader id!",
                    "System message", JOptionPane.INFORMATION_MESSAGE);
        } else {
            // pesquisar leitora no BD
            try {
                String dataInicioLeitoraAUX = "";
                String dataFimLeitoraAUX = "";

                Class.forName(DRIVER);
                con = (Connection) DriverManager.getConnection(URL, USER, PASS);

                // pesquisar com filtro id leitora
                String query2 = "SELECT * FROM leitoras_osl "
                        + "WHERE reader_id LIKE ?";
                pst = con.prepareStatement(query2);

                pst.setString(1, idLeitora_atualizar.getText() + "%");
                rs = pst.executeQuery();

                if (!rs.next()) {
                    JOptionPane.showMessageDialog(null, "Reader OSL not found!",
                            "System message", JOptionPane.INFORMATION_MESSAGE);
                    //idLeitora_atualizar.setText("");
                } else {
//                        System.out.println("reader_id: " + rs.getString("reader_id") + ", reader_rcf: " + rs.getString("reader_rcf")
//                                + ", reader_active: " + rs.getString("reader_active") + ", begin_date: " + rs.getString("begin_date") + ", end_date: "
//                                + rs.getString("end_date"));

                    idLeitora_atualizar.setText(rs.getString("reader_id"));
                    rcfLeitora_atualizar.setText(rs.getString("reader_rcf"));
                    if (rs.getString("reader_active").equals("Yes")) {
                        estadoLeitora_atualizar.setSelectedIndex(0);
                    } else {
                        estadoLeitora_atualizar.setSelectedIndex(1);
                    }

                    //-----------------
                    dataInicioLeitoraAUX = rs.getString("begin_date");
                    Date dataInicioAUX = new SimpleDateFormat("yyyy-MM-dd").parse(dataInicioLeitoraAUX);
                    dataInicioLeitora_atualizar.setDate(dataInicioAUX);

                    if (rs.getString("end_date") == null) {
                        dataFimLeitora_atualizar.setDate(null);
                    } else {
                        dataFimLeitoraAUX = rs.getString("end_date");
                        Date dataFimAUX = new SimpleDateFormat("yyyy-MM-dd").parse(dataFimLeitoraAUX);
                        dataFimLeitora_atualizar.setDate(dataFimAUX);
                    }
                    //-----------------
                }
            } catch (SQLException se) {
                System.out.println("DB connection failed: " + se);
            } catch (ClassNotFoundException ce) {
                System.out.println("DB Driver Failure: " + ce);

            } catch (ParseException ex) {
                Logger.getLogger(TelaResultados.class
                        .getName()).log(Level.SEVERE, null, ex);
            } finally {
                try {
                    if (rs != null) {
                        rs.close();
                    }
                    if (pst != null) {
                        pst.close();
                    }
                    if (con != null) {
                        con.close();
                    }
                } catch (SQLException e) {
                    System.out.println("Failed to close DB: " + e);
                }
            }
        }
    }//GEN-LAST:event_idLeitora_atualizarActionPerformed

    private void id_pesquisar_deletarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_id_pesquisar_deletarActionPerformed
        pesquisarDados();
        id_pesquisar_deletar.setText("");
        limparSelecaoTabelas();
    }//GEN-LAST:event_id_pesquisar_deletarActionPerformed

    private void id_pesquisar_buscarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_id_pesquisar_buscarActionPerformed
        //pesquisarDados();
        exibirTabelas();
        id_pesquisar_buscar.setText("");
        limparSelecaoTabelas();
    }//GEN-LAST:event_id_pesquisar_buscarActionPerformed

    private void opcao_filtroData_buscarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_opcao_filtroData_buscarActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_opcao_filtroData_buscarActionPerformed

    private void tipoRegistro_buscarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tipoRegistro_buscarActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_tipoRegistro_buscarActionPerformed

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
        } catch (ClassNotFoundException | InstantiationException | IllegalAccessException | javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(TelaResultados.class
                    .getName()).log(java.util.logging.Level.SEVERE, null, ex);

        }
        //</editor-fold>

        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(() -> {
            new TelaResultados().setVisible(true);
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton botao_cancelar_atualizar;
    private javax.swing.JButton botao_cancelar_buscar;
    private javax.swing.JButton botao_cancelar_cadastrar;
    private javax.swing.JButton botao_cancelar_deletar;
    private javax.swing.JButton botao_excluirDados_deletar;
    private javax.swing.JButton botao_exportarDados_buscar;
    private javax.swing.JButton botao_mudar_atualizar;
    private javax.swing.JButton botao_novo_cadastrar;
    private javax.swing.JButton botao_pesquisarDados_buscar;
    private com.toedter.calendar.JDateChooser dataFimDosimetro_atualizar;
    private com.toedter.calendar.JDateChooser dataFimDosimetro_cadastrar;
    private com.toedter.calendar.JDateChooser dataFimLeitora_atualizar;
    private com.toedter.calendar.JDateChooser dataFimLeitora_cadastrar;
    private com.toedter.calendar.JDateChooser dataInicioDosimetro_atualizar;
    private com.toedter.calendar.JDateChooser dataInicioDosimetro_cadastrar;
    private com.toedter.calendar.JDateChooser dataInicioLeitora_atualizar;
    private com.toedter.calendar.JDateChooser dataInicioLeitora_cadastrar;
    private javax.swing.JTextField eccHp007_atualizar;
    private javax.swing.JTextField eccHp007_cadastrar;
    private javax.swing.JTextField eccHp10_atualizar;
    private javax.swing.JTextField eccHp10_cadastrar;
    private javax.swing.JComboBox<String> estadoLeitora_atualizar;
    private javax.swing.JComboBox<String> estadoLeitora_cadastrar;
    private com.toedter.calendar.JDateChooser filtroData_buscar;
    private com.toedter.calendar.JDateChooser filtroData_deletar;
    private javax.swing.JTextField idDosimetro_atualizar;
    private javax.swing.JTextField idDosimetro_cadastrar;
    private javax.swing.JTextField idLeitora_atualizar;
    private javax.swing.JTextField idLeitora_cadastrar;
    private javax.swing.JTextField id_pesquisar_buscar;
    private javax.swing.JTextField id_pesquisar_deletar;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel17;
    private javax.swing.JLabel jLabel19;
    private javax.swing.JLabel jLabel39;
    private javax.swing.JLabel jLabel46;
    private javax.swing.JLabel jLabel50;
    private javax.swing.JLabel jLabel51;
    private javax.swing.JLabel jLabel52;
    private javax.swing.JLabel jLabel53;
    private javax.swing.JLabel jLabel54;
    private javax.swing.JLabel jLabel55;
    private javax.swing.JLabel jLabel56;
    private javax.swing.JLabel jLabel57;
    private javax.swing.JLabel jLabel58;
    private javax.swing.JLabel jLabel59;
    private javax.swing.JLabel jLabel60;
    private javax.swing.JLabel jLabel68;
    private javax.swing.JLabel jLabel69;
    private javax.swing.JLabel jLabel70;
    private javax.swing.JLabel jLabel71;
    private javax.swing.JLabel jLabel72;
    private javax.swing.JLabel jLabel73;
    private javax.swing.JLabel jLabel74;
    private javax.swing.JLabel jLabel77;
    private javax.swing.JLabel jLabel78;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private javax.swing.JPanel jPanel7;
    private javax.swing.JPanel jPanel8;
    private javax.swing.JPanel jPanel9;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JScrollPane jScrollPane5;
    private javax.swing.JScrollPane jScrollPane6;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator10;
    private javax.swing.JSeparator jSeparator11;
    private javax.swing.JSeparator jSeparator12;
    private javax.swing.JSeparator jSeparator14;
    private javax.swing.JCheckBox opcao_filtroData_buscar;
    private javax.swing.JCheckBox opcao_filtroData_deletar;
    private javax.swing.JTabbedPane painel_Resultados;
    private javax.swing.JTextField rcfLeitora_atualizar;
    private javax.swing.JTextField rcfLeitora_cadastrar;
    private javax.swing.JTable tabela_EccDosimetros_resultados;
    private javax.swing.JTable tabela_HistoricoBranco_resultados;
    private javax.swing.JTable tabela_HistoricoDose_resultados;
    private javax.swing.JTable tabela_RcfReader_resultados;
    private javax.swing.JComboBox<String> tipoRegistro_atualizar;
    private javax.swing.JComboBox<String> tipoRegistro_buscar;
    private javax.swing.JComboBox<String> tipoRegistro_cadastrar;
    private javax.swing.JComboBox<String> tipoRegistro_deletar;
    // End of variables declaration//GEN-END:variables
}
