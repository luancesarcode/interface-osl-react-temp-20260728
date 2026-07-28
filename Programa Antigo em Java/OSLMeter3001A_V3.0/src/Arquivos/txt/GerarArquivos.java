// *****************************************
/*
 *    Universidade Federal de Pernambuco
 *         Sistema OSL Automático
 *         (C)2024 Charles Nilton
 *      Data: 30/11/2024, hora: 08:17
 */
// *****************************************
package Arquivos.txt;

import java.io.*;

public class GerarArquivos {
    
    // metodo construtor da classe GerarArquivos
    public GerarArquivos() {
    }
    
    // metodo salvar guarda o conteúdo de uma variavel em um arquivo .txt
    public static void salvar(String arquivo, String conteudo, boolean adicionar)
            throws IOException {

        FileWriter fw = new FileWriter(arquivo, adicionar);

        fw.write(conteudo);
        fw.close();
    }
   
    // metodo abrir carrega conteúdo de um arquivo em uma classe String, se o aquivo
    // não existir, retornará null.
    public static String carregar(String arquivo)
            throws FileNotFoundException, IOException {

        File file = new File(arquivo);

        if (!file.exists()) {
            return null;
        }

        BufferedReader br = new BufferedReader(new FileReader(arquivo));
        StringBuffer bufSaida = new StringBuffer();

        String linha;
        while ((linha = br.readLine()) != null) {
            bufSaida.append(linha + '\n');
        }
        br.close();
        return bufSaida.toString();
    }
}

