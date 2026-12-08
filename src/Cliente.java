import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Scanner;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class Cliente {

    private static final String ENDERECO = "127.0.0.1";
    private static final int PORTA = 5000;

    // Deve ser a mesma chave do Servidor; caso contrário, a descriptografia falha
    private static final String CHAVE = "MariaInez2026Key";

    public static void main(String[] args) {
        try (Socket socket = new Socket(ENDERECO, PORTA);
             BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter saida = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             Scanner teclado = new Scanner(System.in)) {

            System.out.println("Conectado ao Mural Digital da Escola Municipal Maria Inez!");

            boolean rodando = true;
            while (rodando) {
                System.out.println("\n===== MURAL DIGITAL - E. M. MARIA INEZ =====");
                System.out.println("1 - Avisos Urgentes e Reunioes");
                System.out.println("2 - Calendario e Provas");
                System.out.println("3 - Horarios e Cardapio da Merenda");
                System.out.println("4 - Boletim por Matricula");
                System.out.println("0 - Sair");
                System.out.print("Escolha uma opcao: ");

                String opcao = teclado.nextLine().trim();
                String mensagem;

                switch (opcao) {
                    case "1":
                    case "2":
                    case "3":
                        mensagem = "MURAL|" + opcao;
                        break;
                    case "4":
                        System.out.print("Digite a matricula do aluno (6 digitos): ");
                        String matricula = teclado.nextLine().trim();
                        mensagem = "BOLETIM|" + matricula;
                        break;
                    case "0":
                        mensagem = "SAIR";
                        rodando = false;
                        break;
                    default:
                        System.out.println("Opcao invalida!");
                        continue;
                }

                String cripto = criptografar(mensagem);
                System.out.println("[REDE] Enviando (criptografado): " + cripto);
                saida.println(cripto);

                String resposta = entrada.readLine();
                if (resposta == null) {
                    System.out.println("Servidor encerrou a conexao.");
                    break;
                }
                System.out.println("\n" + descriptografar(resposta));

                // Se houver outra mensagem pendente, é o aviso de encerramento enviado pelo servidor
                if (entrada.ready()) {
                    String extra = entrada.readLine();
                    if (extra != null) {
                        System.out.println(descriptografar(extra));
                    }
                    break;
                }
            }
            System.out.println("\nConexao encerrada.");

        } catch (IOException e) {
            System.err.println("Nao foi possivel conectar. O servidor esta rodando? (" + e.getMessage() + ")");
        } catch (Exception e) {
            System.err.println("Erro: " + e.getMessage());
        }
    }

    // Mesma lógica do Servidor: AES/CBC, IV aleatório no início e codificação em Base64
    private static String criptografar(String texto) throws Exception {
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(CHAVE.getBytes(StandardCharsets.UTF_8), "AES"),
                new IvParameterSpec(iv));
        byte[] cifrado = cipher.doFinal(texto.getBytes(StandardCharsets.UTF_8));

        byte[] saida = new byte[iv.length + cifrado.length];
        System.arraycopy(iv, 0, saida, 0, iv.length);
        System.arraycopy(cifrado, 0, saida, iv.length, cifrado.length);
        return Base64.getEncoder().encodeToString(saida);
    }

    private static String descriptografar(String base64) throws Exception {
        byte[] dados = Base64.getDecoder().decode(base64);
        byte[] iv = new byte[16];
        byte[] cifrado = new byte[dados.length - 16];
        System.arraycopy(dados, 0, iv, 0, 16);
        System.arraycopy(dados, 16, cifrado, 0, cifrado.length);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE,
                new SecretKeySpec(CHAVE.getBytes(StandardCharsets.UTF_8), "AES"),
                new IvParameterSpec(iv));
        return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
    }
}