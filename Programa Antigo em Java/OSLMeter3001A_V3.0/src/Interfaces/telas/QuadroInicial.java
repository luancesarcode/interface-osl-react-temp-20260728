// *****************************************
/*  
 *   RADinstruments LTDA - LMRI/DEN/UFPE
 *       Sistema OSL Automático V3.0
 *         (C)2025 Charles Nilton
 *      Data: 02/01/2025, hora: 20:29
 */
// *****************************************

package Interfaces.telas;

import java.awt.Font;
import java.awt.font.TextAttribute;
import java.io.IOException;
import java.util.Map;
import java.awt.Color;

public class QuadroInicial extends javax.swing.JInternalFrame {

    
    public QuadroInicial() {
        initComponents();
    }

    
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jLabel2 = new javax.swing.JLabel();
        jLabel1 = new javax.swing.JLabel();
        linkSite = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();

        setBackground(new java.awt.Color(224, 224, 224));
        setBorder(null);
        setForeground(new java.awt.Color(224, 224, 224));
        setPreferredSize(new java.awt.Dimension(800, 600));

        jLabel2.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/DosimetroPessoal_600x177.png"))); // NOI18N

        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Imagens/png/radinstruments_250x37.png"))); // NOI18N

        linkSite.setFont(new java.awt.Font("sansserif", 1, 12)); // NOI18N
        linkSite.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        linkSite.setText("https://radinstruments.com.br/");
        linkSite.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        linkSite.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                linkSiteMouseClicked(evt);
            }
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                linkSiteMouseEntered(evt);
            }
            public void mouseExited(java.awt.event.MouseEvent evt) {
                linkSiteMouseExited(evt);
            }
        });

        jLabel3.setFont(new java.awt.Font("sansserif", 1, 12)); // NOI18N
        jLabel3.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        jLabel3.setText("radinstrumentos@gmail.com");
        jLabel3.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                jLabel3MouseClicked(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addComponent(jLabel1))
                            .addComponent(linkSite, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel3, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 254, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(28, 28, 28))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(jLabel2)
                        .addGap(76, 76, 76))))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(42, 42, 42)
                .addComponent(jLabel2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 205, Short.MAX_VALUE)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel3)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(linkSite)
                .addGap(71, 71, 71))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void linkSiteMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_linkSiteMouseClicked
        try {
            Runtime.getRuntime().exec("cmd.exe /C start " + "https://radinstruments.com.br/");
        } catch (IOException ex) {
            System.out.println(ex.getMessage());
        }
    }//GEN-LAST:event_linkSiteMouseClicked

    private void linkSiteMouseEntered(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_linkSiteMouseEntered
        Font font = linkSite.getFont();
        Map attributes = font.getAttributes();
        attributes.put(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON);
        linkSite.setFont(font.deriveFont(attributes));
        linkSite.setForeground(Color.BLUE);
    }//GEN-LAST:event_linkSiteMouseEntered

    private void linkSiteMouseExited(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_linkSiteMouseExited
        linkSite.setForeground(Color.BLACK);
        Font font = linkSite.getFont();
        Map attributes = font.getAttributes();
        attributes.put(TextAttribute.UNDERLINE, -1);
        linkSite.setFont(font.deriveFont(attributes));
    }//GEN-LAST:event_linkSiteMouseExited

    private void jLabel3MouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_jLabel3MouseClicked
        try {
            Runtime.getRuntime().exec("cmd.exe /C start " + "https://mail.google.com/");
        } catch (IOException ex) {
            System.out.println(ex.getMessage());
        }
    }//GEN-LAST:event_jLabel3MouseClicked


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel linkSite;
    // End of variables declaration//GEN-END:variables
}
