import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class Servidor {

    private static final int PORTA = 5000;
    private static final String ENDERECO = "127.0.0.1";

    // A chave deve ter 16 caracteres e ser a mesma utilizada no Cliente
    private static final String CHAVE = "MariaInez2026Key";
    private static final int MAX_ERROS = 3;

    // Armazenamento em memória (sem banco de dados)
    private static final HashMap<String, String> mural = new HashMap<>();
    private static final HashMap<String, String> boletins = new HashMap<>();

    public static void main(String[] args) {
        carregarDados();

        try (ServerSocket servidor = new ServerSocket(PORTA, 50, InetAddress.getByName(ENDERECO))) {
            System.out.println("Servidor rodando em " + ENDERECO + ":" + PORTA);
            System.out.println("Esperando clientes...\n");

            while (true) {
                Socket socket = servidor.accept();
                System.out.println("[CONEXAO] Cliente conectado: " + socket.getRemoteSocketAddress());
                // Cada cliente é atendido em uma thread própria, permitindo conexões simultâneas
                new Thread(() -> atender(socket)).start();
            }
        } catch (IOException e) {
            System.err.println("Erro no servidor: " + e.getMessage());
        }
    }

    private static void carregarDados() {
        mural.put("1", "AVISOS URGENTES E REUNIOES\n"
                + " - Reuniao de pais e mestres: sexta-feira, 19h, no patio da escola.\n"
                + " - Amanha a turma do 5o ano entra as 9h (falta de professor).");

        mural.put("2", "CALENDARIO E PROVAS\n"
                + " - Prova de Matematica: 10/12\n"
                + " - Prova de Portugues: 12/12\n"
                + " - Ultimo dia de aula do ano: 19/12");

        mural.put("3", "HORARIOS E CARDAPIO DA MERENDA\n"
                + " - Aulas: 7h30 as 11h30 (matutino) | 13h as 17h (vespertino)\n"
                + " - Segunda: arroz, feijao e frango | Terca: macarronada\n"
                + " - Quarta: sopa de legumes | Quinta: arroz e carne moida\n"
                + " - Sexta: fruta e bolo caseiro");

        // Dados fictícios, apenas para teste. A chave do mapa é a matrícula
        boletins.put("202601", "Aluno: Ana Souza\n"
                + " Matematica: 8,5 | Portugues: 9,0 | Ciencias: 7,5\n"
                + " Frequencia: 96%");
        boletins.put("202602", "Aluno: Bruno Lima\n"
                + " Matematica: 6,0 | Portugues: 7,0 | Ciencias: 6,5\n"
                + " Frequencia: 88%");
        boletins.put("202603", "Aluno: Carla Mendes\n"
                + " Matematica: 9,5 | Portugues: 8,5 | Ciencias: 9,0\n"
                + " Frequencia: 99%");
    }

    private static void atender(Socket socket) {
        int erros = 0;

        try (Socket s = socket;
             BufferedReader entrada = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter saida = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {

            String linha;
            while ((linha = entrada.readLine()) != null) {
                // Exibe a mensagem como ela trafega na rede (criptografada)
                System.out.println("[REDE] Recebido (criptografado): " + linha);

                String pedido = descriptografar(linha);
                System.out.println("[SERVIDOR] Mensagem descriptografada: " + pedido);

                if (pedido.equals("SAIR")) {
                    saida.println(criptografar("Ate logo!"));
                    break;
                }

                String resposta;
                String[] partes = pedido.split("\\|", 2);

                switch (partes[0]) {
                    case "MURAL":
                        String categoria = partes.length > 1 ? partes[1] : "";
                        resposta = mural.getOrDefault(categoria, "Categoria invalida.");
                        break;

                    case "BOLETIM":
                        String matricula = partes.length > 1 ? partes[1].trim() : "";

                        // A matrícula deve conter exatamente 6 dígitos numéricos
                        if (!matricula.matches("\\d{6}")) {
                            erros++;
                            resposta = "Matricula invalida. Use 6 digitos numericos.";
                        } else if (!boletins.containsKey(matricula)) {
                            erros++;
                            resposta = "Matricula nao encontrada.";
                        } else {
                            // Retorna somente o boletim da matrícula informada
                            resposta = boletins.get(matricula);
                        }
                        break;

                    default:
                        resposta = "Comando desconhecido.";
                }

                String respostaCripto = criptografar(resposta);
                System.out.println("[REDE] Enviando (criptografado): " + respostaCripto + "\n");
                saida.println(respostaCripto);

                // Limita as tentativas inválidas para dificultar a descoberta de matrículas
                if (erros >= MAX_ERROS) {
                    saida.println(criptografar("Muitas tentativas invalidas. Conexao encerrada."));
                    System.out.println("[SEGURANCA] Conexao encerrada por excesso de erros.");
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Erro ao atender cliente: " + e.getMessage());
        }
        System.out.println("[CONEXAO] Cliente desconectado.\n");
    }

    // Criptografia AES no modo CBC, com um IV aleatório para cada mensagem.
    // O IV é enviado no início do conteúdo para que o destinatário consiga descriptografar.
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

        // Separa o IV (primeiros 16 bytes) do conteúdo cifrado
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