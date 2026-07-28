// *****************************************
/*
 *    Universidade Federal de Pernambuco
 *         Sistema OSL Automático
 *         (C)2024 Charles Nilton
 *      Data: 30/11/2024, hora: 08:17
 */
// *****************************************
package Sons.wav;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

public class TocarSons {

    private Clip clip;
    private AudioInputStream audioIn;

    public void iniciarWav(String wav) {
        try {
            audioIn = AudioSystem.getAudioInputStream(new BufferedInputStream(new FileInputStream(wav)));
            clip = AudioSystem.getClip();
            clip.open(audioIn);
            clip.start();
            //clip.loop(Clip.LOOP_CONTINUOUSLY);//comente essa linha caso não deseje um loop    
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public void pararWav() {
        try {
            clip.stop();
            audioIn.close();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}
