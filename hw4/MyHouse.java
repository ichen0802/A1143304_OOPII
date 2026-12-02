import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public class MyHouse extends JPanel {
    public MyHouse() {
        setPreferredSize(new Dimension(500, 400));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // 1. 天空與草地：各占畫布一半
        g.setColor(new Color(135, 206, 235));
        g.fillRect(0, 0, 500, 200);
        g.setColor(new Color(76, 175, 80));
        g.fillRect(0, 200, 500, 200);

        // 2. 太陽：黃色正圓及 8 條光芒
        g.setColor(Color.YELLOW);
        g.fillOval(385, 37, 70, 70);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            int x1 = 420 + (int) Math.round(43 * Math.cos(angle));
            int y1 = 72 + (int) Math.round(43 * Math.sin(angle));
            int x2 = 420 + (int) Math.round(57 * Math.cos(angle));
            int y2 = 72 + (int) Math.round(57 * Math.sin(angle));
            g.drawLine(x1, y1, x2, y2);
        }

        // 3. 雲朵：三個互相重疊的白色橢圓
        g.setColor(Color.WHITE);
        g.fillOval(45, 62, 80, 45);
        g.fillOval(85, 45, 80, 60);
        g.fillOval(125, 62, 80, 45);

        // 4. 房屋主體
        g.setColor(new Color(255, 228, 181));
        g.fillRect(150, 190, 200, 150);
        g.setColor(Color.BLACK);
        g.drawRect(150, 190, 200, 150);

        // 5. 屋頂：僅使用三條 drawLine
        g.setColor(Color.RED);
        g.drawLine(130, 190, 250, 110);
        g.drawLine(250, 110, 370, 190);
        g.drawLine(370, 190, 130, 190);

        // 6. 門與門把
        g.setColor(new Color(139, 69, 19));
        g.fillRoundRect(225, 260, 50, 80, 18, 18);
        g.setColor(Color.YELLOW);
        g.fillOval(261, 299, 8, 8);

        // 7. 兩扇窗戶與十字窗框
        for (int x = 170; x <= 280; x += 110) {
            g.setColor(Color.WHITE);
            g.fillRect(x, 220, 50, 50);
            g.setColor(Color.BLACK);
            g.drawRect(x, 220, 50, 50);
            g.drawLine(x + 25, 220, x + 25, 270);
            g.drawLine(x, 245, x + 50, 245);
        }

        // 8. 右下角簽名
        g.setColor(Color.BLACK);
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        String signature = "A1143304 林奕丞";
        int textWidth = g.getFontMetrics().stringWidth(signature);
        g.drawString(signature, 490 - textWidth, 385);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("我的小房子");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(new MyHouse());
            frame.pack();
            frame.setResizable(false);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
