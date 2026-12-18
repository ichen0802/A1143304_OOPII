import java.awt.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ThreadLocalRandom;
import javax.swing.*;

// 直接啟動可在本機對戰，也能分開啟動伺服器和客戶端。
public class BetDice {
    static final String TITLE = "挑戰一｜下注籌碼";
    static final class GameConfig {
        final int port = 2525, faces = 6, initial = 100;
        private GameConfig() {}
        private static class Holder {
            static final GameConfig INSTANCE = new GameConfig();
        }
        static GameConfig getInstance() { return Holder.INSTANCE; }
    }

    interface WinRule { String judge(int a, int b, int c, int d); }
    static final WinRule SIMPLE = (a,b,c,d) ->
        a+b > c+d ? "WIN" : a+b < c+d ? "LOSE" : "TIE";
    static final WinRule ACTIVE = SIMPLE;
    static int die(int faces) {
        return ThreadLocalRandom.current().nextInt(faces) + 1;
    }

    // 一條連線有自己的籌碼，客戶端只傳下注額。
    static class Round {
        final GameConfig config;
        final WinRule rule;
        int balance;
        Round(GameConfig config, WinRule rule) {
            this.config = config;
            this.rule = rule;
            balance = config.initial;
        }
        String play(String line) {
            String[] parts = line.trim().split("\\s+");
            if (!parts[0].equalsIgnoreCase("ROLL") || parts.length > 2)
                return "ERROR 請輸入 ROLL 或 ROLL 20";
            int bet;
            try { bet = parts.length == 1 ? 0 : Integer.parseInt(parts[1]); }
            catch (NumberFormatException e) { return "ERROR 下注額須為整數"; }
            if (parts.length == 2 && bet <= 0) return "ERROR 下注額須大於零";
            if (bet > balance) return "ERROR 籌碼不足";
            if (bet > Integer.MAX_VALUE - balance) return "ERROR 超過計分上限";
            int n = config.faces;
            return settle(bet, die(n), die(n), die(n), die(n));
        }
        String settle(int bet, int a, int b, int c, int d) {
            String result = rule.judge(a,b,c,d);
            if ("WIN".equals(result)) balance += bet;
            if ("LOSE".equals(result)) balance -= bet;
            return a+","+b+","+c+","+d+","+result+","+balance;
        }
    }

    static BufferedReader reader(Socket s) throws IOException {
        return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    }
    static PrintWriter writer(Socket s) throws IOException {
        return new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
    }
    static void serve(Socket socket, GameConfig config) {
        Round game = new Round(config, ACTIVE);
        try (Socket s = socket) {
            BufferedReader in = reader(s);
            PrintWriter out = writer(s);
            String line;
            while ((line = in.readLine()) != null) {
                if ("BYE".equalsIgnoreCase(line.trim())) break;
                out.println(game.play(line));
            }
        } catch (IOException e) { System.err.println(e.getMessage()); }
    }
    static void listen(ServerSocket server, GameConfig config) {
        try {
            while (!server.isClosed()) {
                Socket client = server.accept();
                new Thread(() -> serve(client, config)).start();
            }
        } catch (IOException e) {
            if (!server.isClosed()) System.err.println(e.getMessage());
        }
    }

    static JLabel label(String text, int size) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        return l;
    }
    static void window(Socket socket, GameConfig config) {
        JFrame frame = new JFrame(TITLE);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(10,14));
        panel.setBorder(BorderFactory.createEmptyBorder(20,24,20,24));
        JPanel top = new JPanel(new GridLayout(4,1,0,7));
        top.add(label(TITLE,22));
        top.add(label("兩顆骰子的總和較大者獲勝",14));
        JLabel score = label("剩餘籌碼   "+config.initial,19);
        score.setForeground(new Color(0,105,96));
        top.add(score);
        JLabel result = label("玩家   –  –      vs      莊家   –  –",18);
        top.add(result);
        panel.add(top,BorderLayout.NORTH);
        JTextArea log = new JTextArea(9,38);
        log.setEditable(false);
        log.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,15));
        log.setMargin(new Insets(8,10,8,10));
        log.setText("每局各擲兩顆骰子。平手不扣點，練習局不計籌碼。\n");
        panel.add(new JScrollPane(log),BorderLayout.CENTER);
        JPanel controls = new JPanel();
        JTextField amount = new JTextField("20",5);
        JButton roll = new JButton("下注擲骰"), free = new JButton("練習"), restart = new JButton("重新開始");
        controls.add(new JLabel("下注額"));
        controls.add(amount);
        controls.add(roll);
        controls.add(free);
        controls.add(restart);
        panel.add(controls,BorderLayout.SOUTH);
        java.awt.event.ActionListener action = event -> {
            boolean practice = event.getSource() == free;
            String value = amount.getText().trim();
            if (!practice && !value.matches("[0-9]+")) {
                log.append("請輸入正整數。\n");
                return;
            }
            String request = practice ? "ROLL" : "ROLL "+value;
            roll.setEnabled(false);
            free.setEnabled(false);
            restart.setEnabled(false);
            new SwingWorker<String,Void>() {
                protected String doInBackground() throws IOException {
                    writer(socket).println(request);
                    String reply = reader(socket).readLine();
                    if (reply == null) throw new EOFException();
                    return reply;
                }
                protected void done() {
                    restart.setEnabled(true);
                    try {
                        String reply = get();
                        if (reply.startsWith("ERROR ")) log.append(reply.substring(6)+"\n");
                        else {
                            String[] f = reply.split(",");
                            String outcome = f[4].equals("WIN") ? "贏" : f[4].equals("LOSE") ? "輸" : "平手";
                            String dice = "玩家 "+f[0]+"、"+f[1]+"    vs    莊家 "+f[2]+"、"+f[3];
                            result.setText(dice+"     "+outcome);
                            score.setText("剩餘籌碼   "+f[5]);
                            log.append((practice ? "練習" : "下注 "+value)+"    "+dice+"    "+outcome+"    餘額 "+f[5]+"\n");
                            if ("0".equals(f[5])) log.append("籌碼用完了，可以練習或重新開始。\n");
                        }
                        roll.setEnabled(true);
                        free.setEnabled(true);
                    } catch (Exception e) { log.append("連線中斷，請重新開始。\n"); }
                    log.setCaretPosition(log.getDocument().getLength());
                }
            }.execute();
        };
        roll.addActionListener(action);
        free.addActionListener(action);
        restart.addActionListener(e -> {
            try {
                Socket next = connect(socket.getInetAddress(), socket.getPort());
                socket.close();
                frame.dispose();
                window(next,config);
            } catch (IOException ex) { log.append("無法重新連線，請確認伺服器。\n"); }
        });
        frame.setContentPane(panel);
        frame.getRootPane().setDefaultButton(roll);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
    static Socket connect(InetAddress host, int port) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host,port),3000);
        s.setSoTimeout(5000);
        return s;
    }
    public static void main(String[] args) throws IOException {
        GameConfig config = GameConfig.getInstance();
        if (args.length > 0 && args[0].equals("server")) {
            try (ServerSocket server = new ServerSocket(config.port)) {
                System.out.println(TITLE+"  port "+server.getLocalPort());
                listen(server,config);
            }
            return;
        }
        InetAddress local = InetAddress.getLoopbackAddress();
        ServerSocket embedded = null;
        if (args.length == 0 || args[0].equals("test")) {
            ServerSocket server = new ServerSocket(0,10,local);
            embedded = server;
            Thread t = new Thread(() -> listen(server,config));
            t.setDaemon(true);
            t.start();
        }
        if (args.length > 0 && args[0].equals("test")) {
            try { test(config,embedded.getLocalPort()); }
            finally { embedded.close(); }
            return;
        }
        Socket s = embedded == null ? connect(InetAddress.getByName(args.length>1 ? args[1] : "localhost"),config.port)
                                    : connect(local,embedded.getLocalPort());
        SwingUtilities.invokeLater(() -> window(s,config));
    }

    static void check(boolean ok) {
        if (!ok) throw new AssertionError("測試失敗");
    }
    static void test(GameConfig config,int port) throws IOException {
        Round g = new Round(config,ACTIVE);
        check(g.settle(20,6,6,1,2).endsWith("WIN,120"));
        check(g.settle(20,1,2,6,6).endsWith("LOSE,100"));
        check(g.settle(20,3,4,5,2).endsWith("TIE,100"));
        check(g.settle(100,1,2,6,6).endsWith("LOSE,0"));
        check(g.play("ROLL 1").startsWith("ERROR"));
        System.out.println("PASS 100 -> 120 -> 100 -> 100 -> 0");
        check(ACTIVE.judge(3,3,5,6).equals("LOSE"));
        System.out.println("PASS 3,3 vs 5,6 = LOSE");
        try (Socket a = connect(InetAddress.getLoopbackAddress(),port);
             Socket b = connect(InetAddress.getLoopbackAddress(),port)) {
            PrintWriter out = writer(a);
            BufferedReader in = reader(a);
            for (String bad : new String[]{"ROLL 0","ROLL -5","ROLL 101","ROLL abc","ROLL 1 2","ROLL 99999999999"}) {
                out.println(bad);
                check(in.readLine().startsWith("ERROR"));
            }
            out.println("ROLL 20");
            String[] f = in.readLine().split(",");
            check(f[5].equals(f[4].equals("WIN") ? "120" : f[4].equals("LOSE") ? "80" : "100"));
            writer(b).println("ROLL");
            check(reader(b).readLine().endsWith(",100"));
            out.println("BYE");
            check(in.readLine()==null);
            System.out.println("PASS socket / invalid bets / separate sessions / BYE");
        }
    }
}
